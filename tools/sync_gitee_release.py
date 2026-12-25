#!/usr/bin/env python3
"""
本地一键同步 GitHub Release（代码分支、Tag、更新日志与 APK 附件）至 Gitee 镜像。

特点：
- GitHub 侧自动沿用环境变量或 Windows 系统代理拉取 Release 元数据与附件；
- Gitee 侧默认强制直连（绕过本机代理），国内上传 5 MB APK 仅需 1~3 秒；
- 全流程幂等：自动跳过已存在的 Tag 与已上传附件，支持断点重跑；
- 令牌按优先级读取：--token 参数 > GITEE_TOKEN 环境变量 > 仓库根目录 .gitee_token.local（已 gitignore）。

用法示例：
  python tools/sync_gitee_release.py                 # 自动同步最新 GitHub Release
  python tools/sync_gitee_release.py --tag v2.16.0   # 同步指定 Tag
"""

from __future__ import annotations

import argparse
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

GITEE_OWNER = "anonymous-001"
GITEE_REPO = "nanxinshiguang"
GITEE_API_BASE = f"https://gitee.com/api/v5/repos/{GITEE_OWNER}/{GITEE_REPO}"
GITEE_REPO_HOST = f"gitee.com/{GITEE_OWNER}/{GITEE_REPO}.git"
REPO_ROOT = Path(__file__).resolve().parent.parent
LOCAL_TOKEN_FILE = REPO_ROOT / ".gitee_token.local"


def detect_windows_system_proxy() -> str | None:
    if sys.platform != "win32":
        return None
    try:
        import winreg

        with winreg.OpenKey(
            winreg.HKEY_CURRENT_USER,
            r"Software\Microsoft\Windows\CurrentVersion\Internet Settings",
        ) as key:
            enabled, _ = winreg.QueryValueEx(key, "ProxyEnable")
            if not enabled:
                return None
            server, _ = winreg.QueryValueEx(key, "ProxyServer")
            server = str(server).strip()
            if not server:
                return None
            if "=" in server:
                # 格式如 http=127.0.0.1:7890;https=127.0.0.1:7890
                parts = dict(
                    item.split("=", 1) for item in server.split(";") if "=" in item
                )
                server = parts.get("https") or parts.get("http") or ""
            if server and not server.startswith(("http://", "https://", "socks")):
                server = f"http://{server}"
            return server or None
    except Exception:
        return None


def resolve_token(cli_token: str | None) -> str:
    if cli_token and cli_token.strip():
        return cli_token.strip()
    env_token = os.environ.get("GITEE_TOKEN", "").strip()
    if env_token:
        return env_token
    if LOCAL_TOKEN_FILE.is_file():
        file_token = LOCAL_TOKEN_FILE.read_text(encoding="utf-8").strip()
        if file_token:
            return file_token
    raise SystemExit(
        "未检测到 Gitee 私人令牌（GITEE_TOKEN）。请任选一种方式配置后再运行：\n"
        "  1) 写入一次性本地文件（已加入 .gitignore，不会提交）：\n"
        f"     Set-Content -Path \"{LOCAL_TOKEN_FILE}\" -Value \"你的Gitee令牌\"\n"
        "  2) 或配置 Windows 用户环境变量：\n"
        "     [Environment]::SetEnvironmentVariable(\"GITEE_TOKEN\", \"你的Gitee令牌\", \"User\")\n"
        "  3) 或命令行临时传入：python tools/sync_gitee_release.py --token 你的Gitee令牌"
    )


def build_github_env(github_proxy: str | None) -> dict[str, str]:
    env = os.environ.copy()
    proxy = github_proxy
    if proxy is None:
        proxy = env.get("HTTPS_PROXY") or env.get("HTTP_PROXY") or detect_windows_system_proxy()
    if proxy:
        env["HTTP_PROXY"] = proxy
        env["HTTPS_PROXY"] = proxy
    return env


def run_checked(cmd: list[str], env: dict[str, str] | None = None, cwd: Path | None = None) -> str:
    res = subprocess.run(
        cmd,
        env=env,
        cwd=str(cwd or REPO_ROOT),
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    if res.returncode != 0:
        raise RuntimeError(
            f"命令执行失败 ({res.returncode}): {' '.join(cmd)}\n"
            f"stdout: {res.stdout.strip()}\n"
            f"stderr: {res.stderr.strip()}"
        )
    return res.stdout


def resolve_target_tag(cli_tag: str | None, gh_env: dict[str, str]) -> str:
    if cli_tag and cli_tag.strip():
        return cli_tag.strip()
    raw = run_checked(
        ["gh", "release", "view", "--json", "tagName"],
        env=gh_env,
    )
    data = json.loads(raw)
    tag = (data.get("tagName") or "").strip()
    if not tag:
        raise RuntimeError("未能从 GitHub 获取最新 Release Tag，请手动指定 --tag")
    return tag


def make_gitee_opener(gitee_proxy: str | None) -> urllib.request.OpenerDirector:
    if gitee_proxy:
        handler = urllib.request.ProxyHandler({"http": gitee_proxy, "https": gitee_proxy})
    else:
        # 强制直连 Gitee，忽略本机系统代理
        handler = urllib.request.ProxyHandler({})
    return urllib.request.build_opener(handler)


def gitee_api_request(
    opener: urllib.request.OpenerDirector,
    token: str,
    method: str,
    path: str,
    data: dict | None = None,
) -> tuple[int, object]:
    url = f"{GITEE_API_BASE}{path}"
    sep = "&" if "?" in url else "?"
    full_url = f"{url}{sep}access_token={urllib.parse.quote(token)}"
    body_bytes = None
    headers = {"Accept": "application/json", "User-Agent": "nanxinshiguang-local-sync/1.0"}
    if data is not None:
        body_bytes = json.dumps(data, ensure_ascii=False).encode("utf-8")
        headers["Content-Type"] = "application/json; charset=utf-8"
    req = urllib.request.Request(full_url, data=body_bytes, headers=headers, method=method)
    try:
        with opener.open(req, timeout=30) as resp:
            raw = resp.read().decode("utf-8")
            return resp.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", errors="replace")


def sync_git_refs(
    tag: str,
    token: str,
    gh_env: dict[str, str],
    gitee_proxy: str | None,
) -> None:
    print(f"[{tag}] 拉取 GitHub 最新标签...", flush=True)
    gh_proxy_args: list[str] = []
    if gh_env.get("HTTPS_PROXY"):
        gh_proxy_args = [
            "-c", f"http.proxy={gh_env['HTTPS_PROXY']}",
            "-c", f"https.proxy={gh_env['HTTPS_PROXY']}",
        ]
    run_checked(["git", *gh_proxy_args, "fetch", "origin", "--tags", "--force"], env=gh_env)

    local_sha = run_checked(["git", "rev-parse", f"refs/tags/{tag}^{{commit}}"]).strip()
    gitee_url = f"https://oauth2:{urllib.parse.quote(token, safe='')}@{GITEE_REPO_HOST}"

    gitee_git_proxy_args = (
        ["-c", f"http.proxy={gitee_proxy}", "-c", f"https.proxy={gitee_proxy}"]
        if gitee_proxy
        else ["-c", "http.proxy=", "-c", "https.proxy="]
    )
    direct_env = os.environ.copy()
    if not gitee_proxy:
        for k in ("HTTP_PROXY", "HTTPS_PROXY", "http_proxy", "https_proxy", "ALL_PROXY", "all_proxy"):
            direct_env.pop(k, None)

    print(f"[{tag}] 同步 main 分支到 Gitee...", flush=True)
    main_res = subprocess.run(
        ["git", *gitee_git_proxy_args, "push", gitee_url, "origin/main:refs/heads/main"],
        cwd=str(REPO_ROOT),
        env=direct_env,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    if main_res.returncode != 0:
        print(f"[{tag}] 提示：同步 main 分支返回非零（忽略继续）：{main_res.stderr.strip()}", flush=True)

    local_tag_sha = run_checked(["git", "rev-parse", f"refs/tags/{tag}"], env=gh_env).strip()
    remote_tag = run_checked(
        ["git", *gitee_git_proxy_args, "ls-remote", "--tags", gitee_url, f"refs/tags/{tag}"],
        env=direct_env,
    ).strip()
    if remote_tag:
        if local_sha not in remote_tag and local_tag_sha not in remote_tag:
            raise RuntimeError(
                f"Gitee 已有标签 {tag} 指向不同提交，拒绝覆盖。\n"
                f"本地提交: {local_sha}\n远端标签: {remote_tag}"
            )
        print(f"[{tag}] Gitee 标签已存在且指向同一提交，跳过推送。", flush=True)
    else:
        print(f"[{tag}] 推送标签 {tag} 到 Gitee...", flush=True)
        run_checked(
            ["git", *gitee_git_proxy_args, "push", gitee_url, f"refs/tags/{tag}:refs/tags/{tag}"],
            env=direct_env,
        )


def fetch_existing_attach_names(
    opener: urllib.request.OpenerDirector,
    token: str,
    rel_id: int,
) -> set[str]:
    status, payload = gitee_api_request(opener, token, "GET", f"/releases/{rel_id}/attach_files")
    if status != 200 or not isinstance(payload, list):
        return set()
    return {
        item["name"] for item in payload
        if isinstance(item, dict) and item.get("name")
    }


def upload_asset_direct(
    token: str,
    rel_id: int,
    asset: Path,
    upload_name: str,
    gitee_proxy: str | None,
) -> tuple[bool, str]:
    curl_bin = shutil.which("curl.exe") or shutil.which("curl")
    if not curl_bin:
        raise RuntimeError("系统未找到 curl，无法上传附件")

    cmd = [
        curl_bin, "-sS", "--http1.1",
        "-H", "Expect:",
        "--connect-timeout", "20",
        "--speed-limit", "1024",
        "--speed-time", "45",
        "--max-time", "180",
        "-w", "\n%{http_code}",
    ]
    if gitee_proxy:
        cmd.extend(["-x", gitee_proxy])
    else:
        cmd.extend(["--noproxy", "*"])
    cmd.extend([
        "-X", "POST",
        f"{GITEE_API_BASE}/releases/{rel_id}/attach_files?access_token={urllib.parse.quote(token)}",
        "-F", f"file=@{asset};filename={upload_name}",
    ])

    res = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    lines = res.stdout.strip().splitlines()
    code = int(lines[-1]) if lines and lines[-1].isdigit() else 0
    if res.returncode == 0 and 200 <= code < 300:
        return True, ""
    if res.returncode != 0:
        return False, f"curl rc={res.returncode} stderr={res.stderr.strip()}"
    return False, f"HTTP {code}: {' '.join(lines[:-1])}"


def main() -> int:
    parser = argparse.ArgumentParser(description="本地一键同步 GitHub Release 至 Gitee 镜像")
    parser.add_argument("--tag", help="指定 Release Tag（如 v2.16.0），省略则同步最新 Release")
    parser.add_argument("--token", help="Gitee 私人令牌（默认读取 GITEE_TOKEN 环境变量或 .gitee_token.local）")
    parser.add_argument("--github-proxy", help="拉取 GitHub 时使用的代理（默认自动读取环境变量或 Windows 系统代理）")
    parser.add_argument("--gitee-proxy", default=None, help="推送 Gitee 时使用的代理（默认强制直连）")
    parser.add_argument("--skip-git", action="store_true", help="跳过推送分支和 Tag，仅同步 Release 文案与附件")
    args = parser.parse_args()

    token = resolve_token(args.token)
    gh_env = build_github_env(args.github_proxy)
    tag = resolve_target_tag(args.tag, gh_env)
    opener = make_gitee_opener(args.gitee_proxy)

    print(f"=== 开始本地同步 {tag} 至 Gitee ({GITEE_OWNER}/{GITEE_REPO}) ===", flush=True)

    if not args.skip_git:
        sync_git_refs(tag=tag, token=token, gh_env=gh_env, gitee_proxy=args.gitee_proxy)

    with tempfile.TemporaryDirectory(prefix=f"gitee_sync_{tag}_") as tmp_dir:
        tmp_path = Path(tmp_dir)
        print(f"[{tag}] 从 GitHub 下载 Release 元数据与附件...", flush=True)
        meta_raw = run_checked(
            ["gh", "release", "view", tag, "--json", "tagName,name,body,isPrerelease,isDraft"],
            env=gh_env,
        )
        meta = json.loads(meta_raw)
        if meta.get("isDraft"):
            print(f"[{tag}] GitHub Release 仍为 Draft，跳过同步。", flush=True)
            return 0

        run_checked(
            ["gh", "release", "download", tag, "--dir", str(tmp_path), "--clobber"],
            env=gh_env,
        )
        assets = sorted(p for p in tmp_path.iterdir() if p.is_file())
        print(f"[{tag}] 已下载 {len(assets)} 个附件。", flush=True)

        name = (meta.get("name") or tag).strip()
        body = (meta.get("body") or "").strip() or f"Release {tag}"
        prerelease = bool(meta.get("isPrerelease", False))

        status, existing = gitee_api_request(
            opener, token, "GET", f"/releases/tags/{urllib.parse.quote(tag)}"
        )
        if status == 200 and isinstance(existing, dict) and existing.get("id"):
            rel_id = int(existing["id"])
            print(f"[{tag}] Gitee Release 已存在 (id={rel_id})，更新说明...", flush=True)
            p_status, p_resp = gitee_api_request(
                opener, token, "PATCH", f"/releases/{rel_id}",
                {"tag_name": tag, "name": name, "body": body, "prerelease": prerelease},
            )
            if not (200 <= p_status < 300):
                raise RuntimeError(f"PATCH 失败 HTTP {p_status}: {p_resp}")
        elif status == 404 or (status == 200 and not (isinstance(existing, dict) and existing.get("id"))):
            print(f"[{tag}] 创建 Gitee Release '{name}'...", flush=True)
            c_status, c_resp = gitee_api_request(
                opener, token, "POST", "/releases",
                {
                    "tag_name": tag,
                    "name": name,
                    "body": body,
                    "prerelease": prerelease,
                    "target_commitish": tag,
                },
            )
            if not (200 <= c_status < 300) or not isinstance(c_resp, dict):
                raise RuntimeError(f"POST 失败 HTTP {c_status}: {c_resp}")
            rel_id = int(c_resp["id"])
        else:
            raise RuntimeError(f"查询 Gitee Release 失败 HTTP {status}: {existing}")

        existing_names = fetch_existing_attach_names(opener, token, rel_id)
        for asset in assets:
            upload_name = asset.name.replace("-x86_64-release.apk", "-x86_64.apk")
            if upload_name in existing_names or asset.name in existing_names:
                print(f"[{tag}] 附件已存在，跳过: {upload_name}", flush=True)
                continue

            uploaded = False
            last_err = ""
            for attempt in range(1, 4):
                t0 = time.monotonic()
                print(
                    f"[{tag}] 直连上传 ({attempt}/3): {upload_name} ({asset.stat().st_size / 1048576:.2f} MB)...",
                    flush=True,
                )
                ok, err = upload_asset_direct(
                    token=token,
                    rel_id=rel_id,
                    asset=asset,
                    upload_name=upload_name,
                    gitee_proxy=args.gitee_proxy,
                )
                if ok:
                    elapsed = time.monotonic() - t0
                    existing_names.add(upload_name)
                    print(f"[{tag}] 上传成功 ({elapsed:.1f}s): {upload_name}", flush=True)
                    uploaded = True
                    break
                last_err = err
                print(f"[{tag}] 第 {attempt} 次上传异常 ({last_err})，复核远端列表...", flush=True)
                existing_names = fetch_existing_attach_names(opener, token, rel_id)
                if upload_name in existing_names or asset.name in existing_names:
                    print(f"[{tag}] 远端已存在该附件，视为成功: {upload_name}", flush=True)
                    uploaded = True
                    break
                if attempt < 3:
                    time.sleep(3 * attempt)
            if not uploaded:
                raise RuntimeError(f"上传附件失败 ({upload_name}): {last_err}")

    print(
        f"\n[{tag}] Gitee 本地同步全部完成！查看：https://gitee.com/{GITEE_OWNER}/{GITEE_REPO}/releases/tag/{tag}",
        flush=True,
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

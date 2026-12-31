#include "libkn_api.h"
#include "napi/native_api.h"
#include "hilog/log.h"
#include <rawfile/raw_file_manager.h>
#include <dlfcn.h>
#include <string>
#include <cstring>
#include <algorithm>
#include <atomic>
#include <chrono>
#include <condition_variable>
#include <deque>
#include <memory>
#include <mutex>
#include <unordered_map>
#include <vector>
#include <sys/types.h>
#include <sys/socket.h>
#include <netdb.h>
#include <netinet/in.h>
#include <netinet/tcp.h>
#include <arpa/inet.h>
#include <unistd.h>
#include <fcntl.h>
#include <poll.h>
#include <errno.h>

extern "C" {
    struct SSL_METHOD;
    struct SSL_CTX;
    struct SSL;
    const SSL_METHOD* TLS_client_method(void);
    SSL_CTX* SSL_CTX_new(const SSL_METHOD* meth);
    void SSL_CTX_free(SSL_CTX* ctx);
    void SSL_CTX_set_verify(SSL_CTX* ctx, int mode, void* callback);
    int SSL_CTX_load_verify_locations(SSL_CTX* ctx, const char* CAfile, const char* CApath);
    int SSL_CTX_set_default_verify_paths(SSL_CTX* ctx);
    SSL* SSL_new(SSL_CTX* ctx);
    void SSL_free(SSL* ssl);
    int SSL_set_fd(SSL* ssl, int fd);
    long SSL_ctrl(SSL* ssl, int cmd, long larg, void* parg);
    int SSL_connect(SSL* ssl);
    int SSL_read(SSL* ssl, void* buf, int num);
    int SSL_write(SSL* ssl, const void* buf, int num);
    int SSL_shutdown(SSL* ssl);
    int SSL_get_error(const SSL* ssl, int ret);
}

namespace {
constexpr int kSslVerifyPeer = 1;
constexpr int kSslCtrlSetTlsextHostname = 55;
constexpr long kTlsextNametypeHostName = 0;
constexpr int kSslErrorWantRead = 2;
constexpr int kSslErrorWantWrite = 3;

struct NativeTlsChannel {
    std::mutex ioMu;
    SSL_CTX* ctx = nullptr;
    SSL* ssl = nullptr;
    int fd = -1;
    int wakePipe[2] = {-1, -1};
    std::atomic<bool> closed{false};

    ~NativeTlsChannel() {
        if (ssl) {
            SSL_shutdown(ssl);
            SSL_free(ssl);
            ssl = nullptr;
        }
        if (ctx) {
            SSL_CTX_free(ctx);
            ctx = nullptr;
        }
        if (fd >= 0) {
            close(fd);
            fd = -1;
        }
        if (wakePipe[0] >= 0) {
            close(wakePipe[0]);
            wakePipe[0] = -1;
        }
        if (wakePipe[1] >= 0) {
            close(wakePipe[1]);
            wakePipe[1] = -1;
        }
    }

    void signalClose() {
        if (!closed.exchange(true)) {
            if (wakePipe[1] >= 0) {
                uint8_t b = 1;
                (void)write(wakePipe[1], &b, 1);
            }
        }
    }
};

static std::mutex g_nativeTlsMu;
static std::unordered_map<int, std::shared_ptr<NativeTlsChannel>> g_nativeTlsChannels;
static std::atomic<int> g_nativeTlsNextHandle{1};

static bool IsIpv4Literal(const char* host) {
    struct in_addr addr{};
    return host && inet_pton(AF_INET, host, &addr) == 1;
}

static bool SetNonBlocking(int fd) {
    int flags = fcntl(fd, F_GETFL, 0);
    if (flags < 0) return false;
    return fcntl(fd, F_SETFL, flags | O_NONBLOCK) == 0;
}

static int PollFdOrWake(int fd, short events, int wakeFd, int timeoutMs) {
    struct pollfd pfds[2];
    pfds[0].fd = fd;
    pfds[0].events = events;
    pfds[0].revents = 0;
    nfds_t nfds = 1;
    if (wakeFd >= 0) {
        pfds[1].fd = wakeFd;
        pfds[1].events = POLLIN;
        pfds[1].revents = 0;
        nfds = 2;
    }
    while (true) {
        int rc = poll(pfds, nfds, timeoutMs);
        if (rc < 0 && errno == EINTR) continue;
        if (rc <= 0) return rc;
        if (nfds == 2 && (pfds[1].revents & (POLLIN | POLLERR | POLLHUP | POLLNVAL))) {
            return -2; // woken by close
        }
        return rc;
    }
}
} // namespace

#ifndef LOG_DOMAIN
#define LOG_DOMAIN 0x0000
#endif

static napi_value MainArkUIViewController(napi_env env, napi_callback_info info) {
    return reinterpret_cast<napi_value>(MainArkUIViewController(env));
}

static napi_env g_bridgeEnv = nullptr;
static napi_ref g_bridgeRef = nullptr;
static napi_threadsafe_function g_vpnTsfn = nullptr;

struct VpnTlsChannel {
    std::mutex mu;
    std::condition_variable cv;
    bool connectDone = false;
    bool connectOk = false;
    bool writeDone = false;
    bool writeOk = false;
    bool closed = false;
    std::deque<uint8_t> readBuf;
};

static std::mutex g_vpnMapMu;
static std::unordered_map<int, std::shared_ptr<VpnTlsChannel>> g_vpnChannels;
static std::atomic<int> g_vpnNextHandle{1};

enum class VpnCmdKind { Connect, Send, Close };

struct VpnCmd {
    VpnCmdKind kind;
    int handle;
    std::string host;
    int port = 0;
    std::vector<uint8_t> data;
};

static napi_value BridgeGetMethodOnEnv(napi_env env, const char* name) {
    if (env == nullptr || g_bridgeRef == nullptr) return nullptr;
    napi_value object = nullptr;
    if (napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok || object == nullptr) return nullptr;
    napi_value function = nullptr;
    if (napi_get_named_property(env, object, name, &function) != napi_ok) return nullptr;
    napi_valuetype type = napi_undefined;
    napi_typeof(env, function, &type);
    return type == napi_function ? function : nullptr;
}

static void VpnTsfnCallJs(napi_env env, napi_value /*js_cb*/, void* /*context*/, void* rawData) {
    std::unique_ptr<VpnCmd> cmd(static_cast<VpnCmd*>(rawData));
    if (!env || !cmd || !g_bridgeRef) return;
    napi_value object = nullptr;
    if (napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok || !object) return;

    if (cmd->kind == VpnCmdKind::Connect) {
        napi_value fn = BridgeGetMethodOnEnv(env, "vpnTlsConnect");
        if (!fn) {
            std::lock_guard<std::mutex> lk(g_vpnMapMu);
            auto it = g_vpnChannels.find(cmd->handle);
            if (it != g_vpnChannels.end()) {
                std::lock_guard<std::mutex> clk(it->second->mu);
                it->second->connectDone = true;
                it->second->connectOk = false;
                it->second->closed = true;
                it->second->cv.notify_all();
            }
            return;
        }
        napi_value args[3];
        napi_create_int32(env, cmd->handle, &args[0]);
        napi_create_string_utf8(env, cmd->host.c_str(), NAPI_AUTO_LENGTH, &args[1]);
        napi_create_int32(env, cmd->port, &args[2]);
        napi_value res = nullptr;
        napi_call_function(env, object, fn, 3, args, &res);
    } else if (cmd->kind == VpnCmdKind::Send) {
        napi_value fn = BridgeGetMethodOnEnv(env, "vpnTlsSend");
        if (!fn) {
            std::lock_guard<std::mutex> lk(g_vpnMapMu);
            auto it = g_vpnChannels.find(cmd->handle);
            if (it != g_vpnChannels.end()) {
                std::lock_guard<std::mutex> clk(it->second->mu);
                it->second->writeDone = true;
                it->second->writeOk = false;
                it->second->cv.notify_all();
            }
            return;
        }
        napi_value args[2];
        void* buf = nullptr;
        napi_create_int32(env, cmd->handle, &args[0]);
        napi_create_arraybuffer(env, cmd->data.size(), &buf, &args[1]);
        if (!cmd->data.empty() && buf) {
            std::memcpy(buf, cmd->data.data(), cmd->data.size());
        }
        napi_value res = nullptr;
        napi_call_function(env, object, fn, 2, args, &res);
    } else if (cmd->kind == VpnCmdKind::Close) {
        napi_value fn = BridgeGetMethodOnEnv(env, "vpnTlsClose");
        if (!fn) return;
        napi_value args[1];
        napi_create_int32(env, cmd->handle, &args[0]);
        napi_value res = nullptr;
        napi_call_function(env, object, fn, 1, args, &res);
    }
}

static napi_value InstallBridge(napi_env env, napi_callback_info info) {
    size_t argc = 1;
    napi_value args[1];
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    if (argc < 1) {
        return nullptr;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(env, args[0], &type);
    if (type != napi_object) {
        return nullptr;
    }
    if (g_bridgeRef != nullptr) {
        napi_delete_reference(env, g_bridgeRef);
        g_bridgeRef = nullptr;
    }
    if (napi_create_reference(env, args[0], 1, &g_bridgeRef) != napi_ok) {
        g_bridgeRef = nullptr;
        return nullptr;
    }
    g_bridgeEnv = env;
    if (g_vpnTsfn == nullptr) {
        napi_value resourceName = nullptr;
        napi_create_string_utf8(env, "nanxin_vpn_tsfn", NAPI_AUTO_LENGTH, &resourceName);
        napi_create_threadsafe_function(
            env, nullptr, nullptr, resourceName, 0, 1, nullptr, nullptr, nullptr, VpnTsfnCallJs, &g_vpnTsfn);
    }
    return nullptr;
}

static napi_value BridgeGetMethod(const char* name) {
    if (g_bridgeEnv == nullptr || g_bridgeRef == nullptr) {
        return nullptr;
    }
    napi_value object = nullptr;
    if (napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok || object == nullptr) {
        return nullptr;
    }
    napi_value function = nullptr;
    if (napi_get_named_property(g_bridgeEnv, object, name, &function) != napi_ok) {
        return nullptr;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(g_bridgeEnv, function, &type);
    return type == napi_function ? function : nullptr;
}

static void BridgeCall1(const char* method, const char* arg) {
    if (g_bridgeEnv == nullptr) {
        return;
    }
    napi_value fn = BridgeGetMethod(method);
    napi_value object = nullptr;
    if (fn == nullptr || napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok) {
        return;
    }
    napi_value argv[1];
    napi_create_string_utf8(g_bridgeEnv, arg == nullptr ? "" : arg, NAPI_AUTO_LENGTH, &argv[0]);
    napi_value result = nullptr;
    napi_call_function(g_bridgeEnv, object, fn, 1, argv, &result);
}

static void BridgeCall2(const char* method, const char* arg1, const char* arg2) {
    if (g_bridgeEnv == nullptr) {
        return;
    }
    napi_value fn = BridgeGetMethod(method);
    napi_value object = nullptr;
    if (fn == nullptr || napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok) {
        return;
    }
    napi_value argv[2];
    napi_create_string_utf8(g_bridgeEnv, arg1 == nullptr ? "" : arg1, NAPI_AUTO_LENGTH, &argv[0]);
    napi_create_string_utf8(g_bridgeEnv, arg2 == nullptr ? "" : arg2, NAPI_AUTO_LENGTH, &argv[1]);
    napi_value result = nullptr;
    napi_call_function(g_bridgeEnv, object, fn, 2, argv, &result);
}

extern "C" void nanxin_bridge_open_url(const char* url) {
    BridgeCall1("openUrl", url);
}

extern "C" void nanxin_bridge_copy_text(const char* label, const char* text) {
    BridgeCall2("copyText", label, text);
}

extern "C" void nanxin_bridge_share_text(const char* text, const char* title) {
    BridgeCall2("shareText", text, title);
}

extern "C" void nanxin_bridge_show_toast(const char* message) {
    BridgeCall1("showToast", message);
}

extern "C" void nanxin_bridge_haptic(const char* kind) {
    BridgeCall1("performHaptic", kind);
}

extern "C" int nanxin_bridge_scan_qr_code() {
    if (g_bridgeEnv == nullptr) {
        return 0;
    }
    napi_value fn = BridgeGetMethod("scanQrCode");
    napi_value object = nullptr;
    if (fn == nullptr || napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok) {
        return 0;
    }
    napi_value result = nullptr;
    if (napi_call_function(g_bridgeEnv, object, fn, 0, nullptr, &result) != napi_ok || result == nullptr) {
        return 0;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(g_bridgeEnv, result, &type);
    if (type != napi_boolean) {
        return 0;
    }
    bool value = false;
    if (napi_get_value_bool(g_bridgeEnv, result, &value) != napi_ok) {
        return 0;
    }
    return value ? 1 : 0;
}

extern "C" int nanxin_bridge_file(int id, const char* name, const void* data, int size) {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("fileDialog");
    napi_value object = nullptr;
    if (!fn || size < 0 || (size && !data) ||
        napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return 0;
    napi_value args[3];
    void* buffer = nullptr;
    if (napi_create_int32(env, id, &args[0]) != napi_ok ||
        napi_create_string_utf8(env, name ? name : "", NAPI_AUTO_LENGTH, &args[1]) != napi_ok ||
        napi_create_arraybuffer(env, size, &buffer, &args[2]) != napi_ok) return 0;
    // Kotlin unpins its array on return, before the user selects a destination.
    if (size) std::memcpy(buffer, data, size);
    napi_value result = nullptr;
    bool started = false;
    return napi_call_function(env, object, fn, 3, args, &result) == napi_ok &&
        napi_get_value_bool(env, result, &started) == napi_ok && started;
}

extern "C" int nanxin_bridge_preview_file(int id, const char* name, const char* mime_type, const void* data, int size) {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("previewFile");
    napi_value object = nullptr;
    if (!fn || size <= 0 || !data || size > 32 * 1024 * 1024 ||
        napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return 0;
    napi_value args[4];
    void* buffer = nullptr;
    if (napi_create_int32(env, id, &args[0]) != napi_ok ||
        napi_create_string_utf8(env, name ? name : "", NAPI_AUTO_LENGTH, &args[1]) != napi_ok ||
        napi_create_string_utf8(env, mime_type ? mime_type : "", NAPI_AUTO_LENGTH, &args[2]) != napi_ok ||
        napi_create_arraybuffer(env, size, &buffer, &args[3]) != napi_ok) return 0;
    std::memcpy(buffer, data, size);
    napi_value result = nullptr;
    bool started = false;
    return napi_call_function(env, object, fn, 4, args, &result) == napi_ok &&
        napi_get_value_bool(env, result, &started) == napi_ok && started;
}

extern "C" int nanxin_bridge_start_location() {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("startLocation");
    napi_value object = nullptr;
    if (!fn || napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return 0;
    napi_value result = nullptr;
    bool started = false;
    return napi_call_function(env, object, fn, 0, nullptr, &result) == napi_ok &&
        napi_get_value_bool(env, result, &started) == napi_ok && started;
}

extern "C" void nanxin_bridge_stop_location() {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("stopLocation");
    napi_value object = nullptr;
    if (!fn || napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return;
    napi_value result = nullptr;
    napi_call_function(env, object, fn, 0, nullptr, &result);
}

extern "C" int nanxin_bridge_check_notification_permission(int id) {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("checkNotificationPermission");
    napi_value object = nullptr;
    if (!fn || napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return 0;
    napi_value arg = nullptr;
    if (napi_create_int32(env, id, &arg) != napi_ok) return 0;
    napi_value result = nullptr;
    bool started = false;
    return napi_call_function(env, object, fn, 1, &arg, &result) == napi_ok &&
        napi_get_value_bool(env, result, &started) == napi_ok && started;
}

extern "C" int nanxin_bridge_request_notification_permission(int id) {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("requestNotificationPermission");
    napi_value object = nullptr;
    if (!fn || napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return 0;
    napi_value arg = nullptr;
    if (napi_create_int32(env, id, &arg) != napi_ok) return 0;
    napi_value result = nullptr;
    bool started = false;
    return napi_call_function(env, object, fn, 1, &arg, &result) == napi_ok &&
        napi_get_value_bool(env, result, &started) == napi_ok && started;
}

extern "C" void nanxin_bridge_open_notification_settings() {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("openNotificationSettings");
    napi_value object = nullptr;
    if (!fn || napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return;
    napi_value result = nullptr;
    napi_call_function(env, object, fn, 0, nullptr, &result);
}

extern "C" int nanxin_bridge_send_local_notification(const char* title, const char* body) {
    napi_env env = g_bridgeEnv;
    napi_value fn = BridgeGetMethod("sendLocalNotification");
    napi_value object = nullptr;
    if (!fn || napi_get_reference_value(env, g_bridgeRef, &object) != napi_ok) return 0;
    napi_value args[2];
    if (napi_create_string_utf8(env, title ? title : "", NAPI_AUTO_LENGTH, &args[0]) != napi_ok ||
        napi_create_string_utf8(env, body ? body : "", NAPI_AUTO_LENGTH, &args[1]) != napi_ok) return 0;
    napi_value result = nullptr;
    bool sent = false;
    return napi_call_function(env, object, fn, 2, args, &result) == napi_ok &&
        napi_get_value_bool(env, result, &sent) == napi_ok && sent;
}

extern "C" void nanxin_hilog(int level, const char* tag, const char* msg) {
    const char* safeTag = (tag && tag[0]) ? tag : "Nanxin";
    const char* safeMsg = msg ? msg : "";
    LogLevel logLevel = LOG_INFO;
    switch (level) {
        case 0:
        case 1:
            logLevel = LOG_DEBUG;
            break;
        case 2:
            logLevel = LOG_INFO;
            break;
        case 3:
            logLevel = LOG_WARN;
            break;
        default:
            logLevel = LOG_ERROR;
            break;
    }
    OH_LOG_Print(LOG_APP, logLevel, 0x0408, safeTag, "%{public}s", safeMsg);
}

extern "C" int nanxin_vpn_tls_connect(const char* host, int port, int timeout_ms) {
    if (!host || !host[0] || port <= 0 || port > 65535) return 0;
    int totalMs = std::max(3000, std::min(15000, timeout_ms > 0 ? timeout_ms : 15000));
    auto deadline = std::chrono::steady_clock::now() + std::chrono::milliseconds(totalMs);
    auto remainingMs = [&]() -> int {
        auto left = std::chrono::duration_cast<std::chrono::milliseconds>(
            deadline - std::chrono::steady_clock::now()).count();
        return left > 0 ? static_cast<int>(left) : 0;
    };

    struct addrinfo hints{};
    hints.ai_family = AF_INET;
    hints.ai_socktype = SOCK_STREAM;
    struct addrinfo* res = nullptr;
    std::string portStr = std::to_string(port);
    int gai = getaddrinfo(host, portStr.c_str(), &hints, &res);
    if (gai != 0 || !res) {
        OH_LOG_Print(LOG_APP, LOG_WARN, 0x0408, "OhosVpnNativeTls",
            "getaddrinfo failed host=%{public}s port=%{public}d gai=%{public}d", host, port, gai);
        return 0;
    }

    int fd = -1;
    for (struct addrinfo* p = res; p != nullptr; p = p->ai_next) {
        int cand = socket(p->ai_family, p->ai_socktype, p->ai_protocol);
        if (cand < 0) continue;
        int one = 1;
        setsockopt(cand, IPPROTO_TCP, TCP_NODELAY, &one, sizeof(one));
        SetNonBlocking(cand);
        int rc = connect(cand, p->ai_addr, p->ai_addrlen);
        if (rc == 0) {
            fd = cand;
            break;
        }
        if (errno == EINPROGRESS) {
            int rem = remainingMs();
            if (rem > 0 && PollFdOrWake(cand, POLLOUT, -1, rem) > 0) {
                int soErr = 0;
                socklen_t len = sizeof(soErr);
                if (getsockopt(cand, SOL_SOCKET, SO_ERROR, &soErr, &len) == 0 && soErr == 0) {
                    fd = cand;
                    break;
                }
            }
        }
        close(cand);
    }
    freeaddrinfo(res);
    if (fd < 0) {
        OH_LOG_Print(LOG_APP, LOG_WARN, 0x0408, "OhosVpnNativeTls",
            "tcp connect failed host=%{public}s port=%{public}d", host, port);
        return 0;
    }

    auto ch = std::make_shared<NativeTlsChannel>();
    ch->fd = fd;
    if (pipe(ch->wakePipe) == 0) {
        SetNonBlocking(ch->wakePipe[0]);
        SetNonBlocking(ch->wakePipe[1]);
    }

    ch->ctx = SSL_CTX_new(TLS_client_method());
    if (!ch->ctx) {
        OH_LOG_Print(LOG_APP, LOG_WARN, 0x0408, "OhosVpnNativeTls", "SSL_CTX_new failed");
        return 0;
    }
    const char* caFile = (access("/etc/ssl/certs/cacert.pem", R_OK) == 0)
        ? "/etc/ssl/certs/cacert.pem"
        : ((access("/system/etc/ssl/certs/cacert.pem", R_OK) == 0) ? "/system/etc/ssl/certs/cacert.pem" : nullptr);
    const char* caPath = (access("/etc/security/certificates", R_OK) == 0)
        ? "/etc/security/certificates"
        : ((access("/system/etc/security/certificates", R_OK) == 0) ? "/system/etc/security/certificates" : nullptr);
    if (caFile || caPath) {
        SSL_CTX_load_verify_locations(ch->ctx, caFile, caPath);
    }
    SSL_CTX_set_default_verify_paths(ch->ctx);
    SSL_CTX_set_verify(ch->ctx, kSslVerifyPeer, nullptr);

    ch->ssl = SSL_new(ch->ctx);
    if (!ch->ssl) {
        OH_LOG_Print(LOG_APP, LOG_WARN, 0x0408, "OhosVpnNativeTls", "SSL_new failed");
        return 0;
    }
    if (!IsIpv4Literal(host) && std::strchr(host, ':') == nullptr) {
        SSL_ctrl(ch->ssl, kSslCtrlSetTlsextHostname, kTlsextNametypeHostName, const_cast<char*>(host));
    }
    SSL_set_fd(ch->ssl, ch->fd);

    while (true) {
        int r = SSL_connect(ch->ssl);
        if (r == 1) break;
        int err = SSL_get_error(ch->ssl, r);
        int rem = remainingMs();
        if (rem <= 0) {
            OH_LOG_Print(LOG_APP, LOG_WARN, 0x0408, "OhosVpnNativeTls",
                "SSL_connect timeout host=%{public}s port=%{public}d err=%{public}d", host, port, err);
            return 0;
        }
        if (err == kSslErrorWantRead || err == kSslErrorWantWrite) {
            short ev = (err == kSslErrorWantRead) ? POLLIN : POLLOUT;
            if (PollFdOrWake(ch->fd, ev, -1, rem) <= 0) {
                OH_LOG_Print(LOG_APP, LOG_WARN, 0x0408, "OhosVpnNativeTls",
                    "SSL_connect poll timeout host=%{public}s port=%{public}d", host, port);
                return 0;
            }
        } else {
            OH_LOG_Print(LOG_APP, LOG_WARN, 0x0408, "OhosVpnNativeTls",
                "SSL_connect failed host=%{public}s port=%{public}d r=%{public}d err=%{public}d errno=%{public}d",
                host, port, r, err, errno);
            return 0;
        }
    }

    int handle = g_nativeTlsNextHandle.fetch_add(1);
    {
        std::lock_guard<std::mutex> lk(g_nativeTlsMu);
        g_nativeTlsChannels[handle] = ch;
    }
    OH_LOG_Print(LOG_APP, LOG_INFO, 0x0408, "OhosVpnNativeTls",
        "native tls connected handle=%{public}d host=%{public}s port=%{public}d", handle, host, port);
    return handle;
}

extern "C" int nanxin_vpn_tls_read(int handle, void* buf, int max_len) {
    if (!buf || max_len <= 0) return -1;
    std::shared_ptr<NativeTlsChannel> ch;
    {
        std::lock_guard<std::mutex> lk(g_nativeTlsMu);
        auto it = g_nativeTlsChannels.find(handle);
        if (it == g_nativeTlsChannels.end()) return -1;
        ch = it->second;
    }
    while (!ch->closed.load()) {
        int err = 0;
        {
            std::lock_guard<std::mutex> lk(ch->ioMu);
            if (ch->closed.load() || !ch->ssl) return -1;
            int r = SSL_read(ch->ssl, buf, max_len);
            if (r > 0) return r;
            err = SSL_get_error(ch->ssl, r);
        }
        if (err == kSslErrorWantRead || err == kSslErrorWantWrite) {
            short ev = (err == kSslErrorWantRead) ? POLLIN : POLLOUT;
            int pr = PollFdOrWake(ch->fd, ev, ch->wakePipe[0], -1);
            if (pr <= 0) return -1;
        } else {
            return -1;
        }
    }
    return -1;
}

extern "C" int nanxin_vpn_tls_write(int handle, const void* buf, int len) {
    if (!buf || len < 0) return 0;
    if (len == 0) return 1;
    std::shared_ptr<NativeTlsChannel> ch;
    {
        std::lock_guard<std::mutex> lk(g_nativeTlsMu);
        auto it = g_nativeTlsChannels.find(handle);
        if (it == g_nativeTlsChannels.end()) return 0;
        ch = it->second;
    }
    const uint8_t* ptr = static_cast<const uint8_t*>(buf);
    int sent = 0;
    auto deadline = std::chrono::steady_clock::now() + std::chrono::seconds(15);
    while (sent < len && !ch->closed.load()) {
        int err = 0;
        {
            std::lock_guard<std::mutex> lk(ch->ioMu);
            if (ch->closed.load() || !ch->ssl) return 0;
            int r = SSL_write(ch->ssl, ptr + sent, len - sent);
            if (r > 0) {
                sent += r;
                continue;
            }
            err = SSL_get_error(ch->ssl, r);
        }
        if (err == kSslErrorWantRead || err == kSslErrorWantWrite) {
            auto left = std::chrono::duration_cast<std::chrono::milliseconds>(
                deadline - std::chrono::steady_clock::now()).count();
            if (left <= 0) return 0;
            short ev = (err == kSslErrorWantRead) ? POLLIN : POLLOUT;
            int pr = PollFdOrWake(ch->fd, ev, ch->wakePipe[0], static_cast<int>(left));
            if (pr <= 0) return 0;
        } else {
            return 0;
        }
    }
    return (sent == len) ? 1 : 0;
}

extern "C" void nanxin_vpn_tls_close(int handle) {
    std::shared_ptr<NativeTlsChannel> ch;
    {
        std::lock_guard<std::mutex> lk(g_nativeTlsMu);
        auto it = g_nativeTlsChannels.find(handle);
        if (it != g_nativeTlsChannels.end()) {
            ch = it->second;
            g_nativeTlsChannels.erase(it);
        }
    }
    if (ch) {
        ch->signalClose();
    }
}

static napi_value DeliverVpnTlsConnect(napi_env env, napi_callback_info info) {
    size_t argc = 2;
    napi_value args[2];
    int32_t handle = 0;
    bool ok = false;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 2 || napi_get_value_int32(env, args[0], &handle) != napi_ok ||
        napi_get_value_bool(env, args[1], &ok) != napi_ok) return nullptr;
    std::shared_ptr<VpnTlsChannel> ch;
    {
        std::lock_guard<std::mutex> lk(g_vpnMapMu);
        auto it = g_vpnChannels.find(handle);
        if (it != g_vpnChannels.end()) ch = it->second;
    }
    if (ch) {
        std::lock_guard<std::mutex> clk(ch->mu);
        ch->connectDone = true;
        ch->connectOk = ok;
        if (!ok) ch->closed = true;
        ch->cv.notify_all();
    }
    return nullptr;
}

static napi_value DeliverVpnTlsData(napi_env env, napi_callback_info info) {
    size_t argc = 2;
    napi_value args[2];
    int32_t handle = 0;
    void* bytes = nullptr;
    size_t length = 0;
    bool isBuf = false;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 2 || napi_get_value_int32(env, args[0], &handle) != napi_ok ||
        napi_is_arraybuffer(env, args[1], &isBuf) != napi_ok || !isBuf ||
        napi_get_arraybuffer_info(env, args[1], &bytes, &length) != napi_ok || !bytes || length == 0) {
        return nullptr;
    }
    std::shared_ptr<VpnTlsChannel> ch;
    {
        std::lock_guard<std::mutex> lk(g_vpnMapMu);
        auto it = g_vpnChannels.find(handle);
        if (it != g_vpnChannels.end()) ch = it->second;
    }
    if (ch) {
        std::lock_guard<std::mutex> clk(ch->mu);
        const uint8_t* src = static_cast<const uint8_t*>(bytes);
        ch->readBuf.insert(ch->readBuf.end(), src, src + length);
        ch->cv.notify_all();
    }
    return nullptr;
}

static napi_value DeliverVpnTlsWrite(napi_env env, napi_callback_info info) {
    size_t argc = 2;
    napi_value args[2];
    int32_t handle = 0;
    bool ok = false;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 2 || napi_get_value_int32(env, args[0], &handle) != napi_ok ||
        napi_get_value_bool(env, args[1], &ok) != napi_ok) return nullptr;
    std::shared_ptr<VpnTlsChannel> ch;
    {
        std::lock_guard<std::mutex> lk(g_vpnMapMu);
        auto it = g_vpnChannels.find(handle);
        if (it != g_vpnChannels.end()) ch = it->second;
    }
    if (ch) {
        std::lock_guard<std::mutex> clk(ch->mu);
        ch->writeDone = true;
        ch->writeOk = ok;
        ch->cv.notify_all();
    }
    return nullptr;
}

static napi_value DeliverVpnTlsClose(napi_env env, napi_callback_info info) {
    size_t argc = 1;
    napi_value args[1];
    int32_t handle = 0;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 1 || napi_get_value_int32(env, args[0], &handle) != napi_ok) return nullptr;
    std::shared_ptr<VpnTlsChannel> ch;
    {
        std::lock_guard<std::mutex> lk(g_vpnMapMu);
        auto it = g_vpnChannels.find(handle);
        if (it != g_vpnChannels.end()) {
            ch = it->second;
            g_vpnChannels.erase(it);
        }
    }
    if (ch) {
        std::lock_guard<std::mutex> clk(ch->mu);
        ch->closed = true;
        ch->cv.notify_all();
    }
    return nullptr;
}

static napi_value NotifyVpnNetworkChanged(napi_env /*env*/, napi_callback_info /*info*/) {
    nanxin_vpn_network_changed();
    return nullptr;
}

static napi_value NotifyVpnAppForeground(napi_env /*env*/, napi_callback_info /*info*/) {
    nanxin_vpn_app_foreground();
    return nullptr;
}

static napi_value DeliverPreviewResult(napi_env env, napi_callback_info info) {
    size_t argc = 2;
    napi_value args[2];
    int32_t id = 0;
    bool ok = false;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 2 || napi_get_value_int32(env, args[0], &id) != napi_ok ||
        napi_get_value_bool(env, args[1], &ok) != napi_ok) return nullptr;
    nanxin_preview_result(id, ok ? 1 : 0);
    return nullptr;
}

static napi_value DeliverLocationUpdate(napi_env env, napi_callback_info info) {
    size_t argc = 3;
    napi_value args[3];
    double lng = 0.0;
    double lat = 0.0;
    int32_t accuracy = -1;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 3 ||
        napi_get_value_double(env, args[0], &lng) != napi_ok ||
        napi_get_value_double(env, args[1], &lat) != napi_ok ||
        napi_get_value_int32(env, args[2], &accuracy) != napi_ok) return nullptr;
    nanxin_location_update(lng, lat, accuracy);
    return nullptr;
}

static napi_value DeliverLocationError(napi_env env, napi_callback_info info) {
    size_t argc = 1;
    napi_value args[1];
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok || argc < 1) {
        nanxin_location_error(nullptr);
        return nullptr;
    }
    size_t length = 0;
    if (napi_get_value_string_utf8(env, args[0], nullptr, 0, &length) != napi_ok) {
        nanxin_location_error(nullptr);
        return nullptr;
    }
    std::string buffer(length + 1, '\0');
    size_t copied = 0;
    if (napi_get_value_string_utf8(env, args[0], &buffer[0], length + 1, &copied) != napi_ok) {
        nanxin_location_error(nullptr);
        return nullptr;
    }
    nanxin_location_error(const_cast<char*>(buffer.c_str()));
    return nullptr;
}

static napi_value DeliverFileResult(napi_env env, napi_callback_info info) {
    size_t argc = 2;
    napi_value args[2];
    int32_t id = 0;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok ||
        argc < 1 || napi_get_value_int32(env, args[0], &id) != napi_ok) return nullptr;
    void* bytes = nullptr;
    size_t length = 0;
    bool valid = false;
    if (argc == 2 && napi_is_arraybuffer(env, args[1], &valid) == napi_ok && valid &&
        napi_get_arraybuffer_info(env, args[1], &bytes, &length) == napi_ok && length <= 16 * 1024 * 1024) {
        nanxin_file_result(id, bytes, static_cast<int32_t>(length));
    } else {
        nanxin_file_result(id, nullptr, -1);
    }
    return nullptr;
}

static napi_value DeliverQrResult(napi_env env, napi_callback_info info) {
    size_t argc = 1;
    napi_value args[1];
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    if (argc < 1 || args[0] == nullptr) {
        nanxin_qr_scan_result(nullptr);
        return nullptr;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(env, args[0], &type);
    if (type != napi_string) {
        nanxin_qr_scan_result(nullptr);
        return nullptr;
    }
    size_t length = 0;
    if (napi_get_value_string_utf8(env, args[0], nullptr, 0, &length) != napi_ok) {
        nanxin_qr_scan_result(nullptr);
        return nullptr;
    }
    std::string buffer(length + 1, '\0');
    size_t copied = 0;
    if (napi_get_value_string_utf8(env, args[0], &buffer[0], length + 1, &copied) != napi_ok) {
        nanxin_qr_scan_result(nullptr);
        return nullptr;
    }
    // libkn_api.h 中 Kotlin/Native @CName 导出签名为 void(void*)
    nanxin_qr_scan_result(const_cast<char*>(buffer.c_str()));
    return nullptr;
}

static napi_value DeliverNotificationPermission(napi_env env, napi_callback_info info) {
    size_t argc = 2;
    napi_value args[2];
    int32_t id = 0;
    bool granted = false;
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok || argc < 2 ||
        napi_get_value_int32(env, args[0], &id) != napi_ok) return nullptr;
    napi_get_value_bool(env, args[1], &granted);
    nanxin_notification_permission_result(id, granted ? 1 : 0);
    return nullptr;
}

static napi_value DeliverSharedText(napi_env env, napi_callback_info info) {
    size_t argc = 1;
    napi_value args[1];
    if (napi_get_cb_info(env, info, &argc, args, nullptr, nullptr) != napi_ok || argc < 1 || args[0] == nullptr) {
        return nullptr;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(env, args[0], &type);
    if (type != napi_string) return nullptr;
    size_t length = 0;
    if (napi_get_value_string_utf8(env, args[0], nullptr, 0, &length) != napi_ok || length == 0) {
        return nullptr;
    }
    std::string buffer(length + 1, '\0');
    size_t copied = 0;
    if (napi_get_value_string_utf8(env, args[0], &buffer[0], length + 1, &copied) != napi_ok) {
        return nullptr;
    }
    nanxin_deliver_shared_text(const_cast<char*>(buffer.c_str()));
    return nullptr;
}

EXTERN_C_START
static napi_value Init(napi_env env, napi_value exports) {
    androidx_compose_ui_arkui_init(env, exports);
    napi_property_descriptor desc[] = {
        {"MainArkUIViewController", nullptr, MainArkUIViewController, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"installBridge", nullptr, InstallBridge, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverFileResult", nullptr, DeliverFileResult, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverPreviewResult", nullptr, DeliverPreviewResult, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverLocationUpdate", nullptr, DeliverLocationUpdate, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverLocationError", nullptr, DeliverLocationError, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverVpnTlsConnect", nullptr, DeliverVpnTlsConnect, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverVpnTlsData", nullptr, DeliverVpnTlsData, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverVpnTlsWrite", nullptr, DeliverVpnTlsWrite, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverVpnTlsClose", nullptr, DeliverVpnTlsClose, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"notifyVpnNetworkChanged", nullptr, NotifyVpnNetworkChanged, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"notifyVpnAppForeground", nullptr, NotifyVpnAppForeground, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverNotificationPermission", nullptr, DeliverNotificationPermission, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverSharedText", nullptr, DeliverSharedText, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"deliverQrResult", nullptr, DeliverQrResult, nullptr, nullptr, nullptr, napi_default, nullptr},
    };
    napi_define_properties(env, exports, sizeof(desc) / sizeof(desc[0]), desc);
    return exports;
}
EXTERN_C_END

static napi_module nanxinModule = {
    .nm_version = 1,
    .nm_flags = 0,
    .nm_filename = nullptr,
    .nm_register_func = Init,
    .nm_modname = "entry",
    .nm_priv = ((void*)0),
    .reserved = { 0 },
};

extern "C" __attribute__((constructor)) void RegisterEntryModule(void)
{
    napi_module_register(&nanxinModule);
}

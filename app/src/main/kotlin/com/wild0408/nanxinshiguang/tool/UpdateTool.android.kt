package com.wild0408.nanxinshiguang.tool

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.net.toUri
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

private const val TAG = "UpdateTool"

data class MatchedApkAsset(
    val asset: ApiAsset,
    val matchedAbi: String,
)

object PlatformUpdateStrategy : KoinComponent {
    val isUpdateSupported: Boolean = true

    private val SUPPORTED_ABIS = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86", "universal")

    fun currentDeviceAbis(): List<String> = runCatching {
        Build.SUPPORTED_ABIS?.toList().orEmpty()
    }.getOrDefault(emptyList())

    /**
     * 预检当前设备是否存在可用网络连接。
     * 在单元测试等无 Koin 上下文环境下默认返回 true，避免阻断网络/模拟测试。
     */
    fun isNetworkAvailable(): Boolean = runCatching {
        val context: Context = get()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching true
        val activeNetwork = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    /**
     * 按设备 ABI 优先级匹配兼容的 APK 资产：
     * 1. 先按 `Build.SUPPORTED_ABIS` 顺序逐个匹配（例如 64 位设备缺少 arm64-v8a 时可降级到 armeabi-v7a）；
     * 2. 若均无匹配，回退到 universal 通用包；
     * 3. 若仍无兼容包，返回 null（由调用方降级为打开发布页，绝不跨架构错配导致无法安装）。
     */
    fun parseTargetAsset(
        response: ApiReleaseResponse,
        deviceAbis: List<String> = currentDeviceAbis(),
    ): MatchedApkAsset? {
        val abiAssetMap = mapAssetsByAbi(response.assets)
        if (abiAssetMap.isEmpty()) return null

        for (abi in deviceAbis) {
            abiAssetMap[abi]?.let { asset ->
                return MatchedApkAsset(asset = asset, matchedAbi = abi)
            }
        }
        abiAssetMap["universal"]?.let { asset ->
            return MatchedApkAsset(asset = asset, matchedAbi = "universal")
        }
        return null
    }

    fun parseTargetUrl(
        response: ApiReleaseResponse,
        deviceAbis: List<String> = currentDeviceAbis(),
    ): String? = parseTargetAsset(response, deviceAbis)?.asset?.downloadUrl

    private fun mapAssetsByAbi(assets: List<ApiAsset>): Map<String, ApiAsset> {
        val strictMap = linkedMapOf<String, ApiAsset>()
        for (asset in assets) {
            val fileName = asset.name.lowercase()
            if (!fileName.endsWith(".apk")) continue

            for (abi in SUPPORTED_ABIS) {
                if (fileName.contains("-$abi-") || fileName.endsWith("-$abi.apk") || fileName.contains("_${abi}_") || fileName.endsWith("_$abi.apk")) {
                    strictMap.putIfAbsent(abi, asset)
                    break
                }
            }
        }
        if (strictMap.isNotEmpty()) return strictMap

        val relaxedMap = linkedMapOf<String, ApiAsset>()
        for (asset in assets) {
            val fileName = asset.name.lowercase()
            if (!fileName.endsWith(".apk")) continue

            for (abi in SUPPORTED_ABIS) {
                if (fileName.contains(abi)) {
                    relaxedMap.putIfAbsent(abi, asset)
                    break
                }
            }
        }
        return relaxedMap
    }

    fun openUrl(url: String): Boolean {
        return try {
            val context: Context = get()
            val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            AppLog.e(TAG, "打开更新链接失败", e)
            false
        }
    }
}

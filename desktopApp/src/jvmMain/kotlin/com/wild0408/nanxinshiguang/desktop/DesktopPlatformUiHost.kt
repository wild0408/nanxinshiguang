package com.wild0408.nanxinshiguang.desktop

import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformCapabilities
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformHaptic
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.qr.renderQrImageBitmap
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.net.URI

/**
 * 桌面预览宿主平台能力实现：将链接打开、剪贴板与提示条桥接到 JVM / AWT。
 */
class DesktopPlatformUiHost(
    private val onToast: (String) -> Unit,
) : PlatformUiHost {

    override val capabilities: PlatformCapabilities = PlatformCapabilities(
        supportsSmsExpressSync = false,
        supportsNotificationExpressListener = false,
        supportsHomeScreenWidgets = false,
        supportsQuickSettingsTiles = false,
        supportsCameraQrScanner = false,
        supportsAlipayAppPay = false,
        supportsInAppApkUpdate = false,
        supportsSystemShare = false,
    )

    override fun openUrl(url: String) {
        runCatching {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI(url))
            }
        }
    }

    override fun copyText(label: String, text: String, sensitive: Boolean) {
        runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
            onToast("已复制：$label")
        }
    }

    override fun readClipboardText(): String? = runCatching {
        val clipboard = Toolkit.getDefaultToolkit().systemClipboard
        if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
            clipboard.getData(DataFlavor.stringFlavor) as? String
        } else {
            null
        }
    }.getOrNull()

    override fun showToast(message: String) {
        onToast(message)
    }

    override fun performHaptic(type: PlatformHaptic) = Unit

    override fun generateQrBitmap(content: String, sizePx: Int): ImageBitmap? =
        renderQrImageBitmap(content, sizePx)
}

package com.wild0408.nanxinshiguang.desktop

import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformCapabilities
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformHaptic
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformNotificationPermission
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.ScheduledCourseReminder
import com.wild0408.nanxinshiguang.core.ui.qr.renderQrImageBitmap
import java.awt.Color
import java.awt.EventQueue
import java.awt.GraphicsEnvironment
import java.awt.KeyboardFocusManager
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.util.concurrent.CompletableFuture
import javax.swing.JFileChooser
import javax.swing.JOptionPane
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.net.URI

/**
 * 桌面宿主平台能力实现：将链接打开、剪贴板与提示条桥接到 JVM / AWT。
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
        supportsKeyFileTransfer = !GraphicsEnvironment.isHeadless(),
        supportsImageSave = !GraphicsEnvironment.isHeadless(),
        supportsInAppFilePreview = !GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported(),
        supportsLocalNotifications = !GraphicsEnvironment.isHeadless() && SystemTray.isSupported(),
    )

    @Volatile
    private var cachedTrayIcon: TrayIcon? = null

    private val reminderScheduler = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "DesktopCourseReminderScheduler").apply { isDaemon = true }
    }
    private val scheduledTasks = mutableListOf<ScheduledFuture<*>>()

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

    override fun pickFileBytes(onResult: (ByteArray?) -> Unit): Boolean =
        chooseFile(null, null, onResult) { file ->
            // Course tables and encrypted keys only. Bound reads even if file size changes.
            val limit = 16 * 1024 * 1024
            file.inputStream().use { it.readNBytes(limit + 1).takeIf { data -> data.size <= limit } }
        }

    override fun saveFileBytes(
        suggestedFileName: String,
        bytes: ByteArray,
        onResult: (Boolean) -> Unit,
    ): Boolean = chooseFile(suggestedFileName, false, onResult) { file ->
        Files.write(file.toPath(), bytes, StandardOpenOption.CREATE_NEW)
        true
    }

    override fun previewFileBytes(
        suggestedFileName: String,
        bytes: ByteArray,
        mimeType: String?,
        onResult: (Boolean) -> Unit,
    ): Boolean {
        if (GraphicsEnvironment.isHeadless() || !Desktop.isDesktopSupported() || bytes.isEmpty()) return false
        val safeName = suggestedFileName.substringAfterLast('/').substringAfterLast('\\')
            .filterNot { it.isISOControl() || it in setOf(':', '*', '?', '"', '<', '>', '|') }
            .trim()
            .trim('.')
            .ifBlank { "preview" }
        CompletableFuture.supplyAsync {
            runCatching {
                val dir = File(System.getProperty("java.io.tmpdir"), "nanxin_preview").apply { mkdirs() }
                val target = File(dir, safeName)
                Files.write(target.toPath(), bytes)
                Desktop.getDesktop().open(target)
                true
            }.getOrDefault(false)
        }.whenComplete { ok, err ->
            EventQueue.invokeLater { onResult(err == null && ok == true) }
        }
        return true
    }

    override fun checkNotificationPermission(onResult: (PlatformNotificationPermission) -> Unit) {
        val status = if (capabilities.supportsLocalNotifications) {
            PlatformNotificationPermission.GRANTED
        } else {
            PlatformNotificationPermission.UNSUPPORTED
        }
        onResult(status)
    }

    override fun requestNotificationPermission(onResult: (Boolean) -> Unit) {
        onResult(capabilities.supportsLocalNotifications)
    }

    override fun sendLocalNotification(title: String, body: String): Boolean {
        if (!capabilities.supportsLocalNotifications) return false
        return runCatching {
            val icon = ensureTrayIcon() ?: return false
            icon.displayMessage(title, body, TrayIcon.MessageType.INFO)
            true
        }.getOrDefault(false)
    }

    override fun scheduleCourseReminders(reminders: List<ScheduledCourseReminder>) {
        cancelCourseReminders()
        val now = System.currentTimeMillis()
        synchronized(scheduledTasks) {
            reminders.forEach { item ->
                val delayMs = item.triggerEpochMillis - now
                if (delayMs > 0L) {
                    val future = reminderScheduler.schedule(
                        { sendLocalNotification(item.title, item.body) },
                        delayMs,
                        TimeUnit.MILLISECONDS,
                    )
                    scheduledTasks += future
                }
            }
        }
    }

    override fun cancelCourseReminders() {
        synchronized(scheduledTasks) {
            scheduledTasks.forEach { it.cancel(false) }
            scheduledTasks.clear()
        }
    }

    private fun ensureTrayIcon(): TrayIcon? {
        cachedTrayIcon?.let { return it }
        synchronized(this) {
            cachedTrayIcon?.let { return it }
            if (!SystemTray.isSupported()) return null
            val img = BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB).apply {
                val g = createGraphics()
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                g.color = Color(0x34, 0x82, 0xFF)
                g.fillOval(1, 1, 14, 14)
                g.dispose()
            }
            val trayIcon = TrayIcon(img, "南信拾光").apply {
                isImageAutoSize = true
            }
            SystemTray.getSystemTray().add(trayIcon)
            cachedTrayIcon = trayIcon
            return trayIcon
        }
    }

    private fun <T> chooseFile(
        suggestedName: String?,
        cancelled: T,
        onResult: (T) -> Unit,
        action: (File) -> T,
    ): Boolean {
        if (GraphicsEnvironment.isHeadless()) return false
        EventQueue.invokeLater {
            val file = runCatching {
                val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
                val chooser = JFileChooser()
                val result = if (suggestedName == null) {
                    chooser.showOpenDialog(owner)
                } else {
                    chooser.selectedFile = File(chooser.currentDirectory, File(suggestedName).name)
                    chooser.showSaveDialog(owner)
                }
                if (result != JFileChooser.APPROVE_OPTION) return@runCatching null
                val selected = chooser.selectedFile
                if (suggestedName != null && selected.exists()) {
                    JOptionPane.showMessageDialog(owner, "文件已存在，请使用新文件名")
                    return@runCatching null
                }
                selected
            }.getOrNull()
            if (file == null) {
                onResult(cancelled)
            } else {
                CompletableFuture.supplyAsync { action(file) }.whenComplete { value, error ->
                    EventQueue.invokeLater { onResult(if (error == null) value else cancelled) }
                }
            }
        }
        return true
    }

    override fun performHaptic(type: PlatformHaptic) = Unit

    override fun generateQrBitmap(content: String, sizePx: Int): ImageBitmap? =
        renderQrImageBitmap(content, sizePx)
}

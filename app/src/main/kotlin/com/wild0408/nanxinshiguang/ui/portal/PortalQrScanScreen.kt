package com.wild0408.nanxinshiguang.ui.portal

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.portal.PortalQrConfirmResult
import com.wild0408.nanxinshiguang.data.portal.PortalQrConfirmSpec
import com.wild0408.nanxinshiguang.data.portal.PortalQrHelper
import com.wild0408.nanxinshiguang.data.portal.PortalQrScanResult
import com.wild0408.nanxinshiguang.data.portal.PortalSession
import com.wild0408.nanxinshiguang.data.repository.PortalBindingState
import com.wild0408.nanxinshiguang.data.repository.PortalCredentialRepository
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val QrSuccessGreen = Color(0xFF2E9E5B)

private const val CLICK_QR_CONFIRM_JS = """
(function() {
  var selectors = 'button, a, input[type="button"], input[type="submit"], .btn, [onclick], div, span';
  var nodes = document.querySelectorAll(selectors);
  var target = null;
  for (var i = 0; i < nodes.length; i++) {
    var el = nodes[i];
    if (el.children && el.children.length > 0 && (el.tagName === 'DIV' || el.tagName === 'SPAN')) continue;
    var text = (el.textContent || el.value || '').replace(/\s+/g, '');
    if (text === '确认登录' || text === '确认授权' || text === '允许登录') {
      target = el;
      break;
    }
  }
  if (!target) {
    for (var j = 0; j < nodes.length; j++) {
      var el2 = nodes[j];
      var text2 = (el2.textContent || el2.value || '').replace(/\s+/g, '');
      if (text2.indexOf('确认登录') !== -1 && (el2.tagName === 'BUTTON' || el2.tagName === 'A' || el2.tagName === 'INPUT')) {
        target = el2;
        break;
      }
    }
  }
  if (!target) return 'not_found:' + document.body.innerText.slice(0, 60);
  try { target.click(); } catch (e) {}
  try { target.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true })); } catch (e) {}
  return 'clicked:' + target.tagName;
})();
"""

private sealed interface QrSheetStage {
    data object Scanning : QrSheetStage
    data object Authorizing : QrSheetStage
    data class ReadyToConfirm(
        val uuid: String,
        val landedUrl: String,
        val landedHtml: String,
        val confirmSpec: PortalQrConfirmSpec?,
        val submitting: Boolean = false,
    ) : QrSheetStage
    data class Confirmed(val message: String) : QrSheetStage
    data class Error(val message: String) : QrSheetStage
}

/**
 * 统一门户电脑端扫码登录底部弹窗（直接从统一门户页右上角按钮拉起）：
 * - 摄像头铺满弹窗，底部悬浮「手电筒」与「相册选图」两枚胶囊按钮；
 * - 扫码成功后整个相机画面淡出，展示当前账号登录信息与「确认登录 / 取消」；
 * - 点击确认后触发动态绘制的绿色「√」动画并自动收起弹窗。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalQrScanBottomSheet(
    show: Boolean,
    onDismiss: () -> Unit,
) {
    val portalSession: PortalSession = koinInject()
    val credentialRepo: PortalCredentialRepository = koinInject()
    val bindingState by credentialRepo.state.collectAsStateWithLifecycle()
    val userProfile by credentialRepo.profile.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var stage by remember { mutableStateOf<QrSheetStage>(QrSheetStage.Scanning) }
    var hiddenWebView by remember { mutableStateOf<WebView?>(null) }
    var hiddenWebReady by remember { mutableStateOf(false) }
    var hiddenWebConfirmed by remember { mutableStateOf(false) }
    val scanLock = remember { AtomicBoolean(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(show) {
        if (show) {
            scanLock.set(false)
            torchEnabled = false
            hiddenWebReady = false
            hiddenWebConfirmed = false
            stage = QrSheetStage.Scanning
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            hasCameraPermission = granted
            if (!granted) {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        } else {
            torchEnabled = false
            boundCamera?.cameraControl?.enableTorch(false)
            hiddenWebView?.stopLoading()
        }
    }

    fun handleQrPayload(rawText: String) {
        if (PortalQrHelper.extractNuistQrUuid(rawText) == null) {
            ToastManager.show("请扫描南信大统一身份认证电脑端登录二维码")
            scanLock.set(false)
            return
        }
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        torchEnabled = false
        boundCamera?.cameraControl?.enableTorch(false)
        hiddenWebReady = false
        hiddenWebConfirmed = false
        stage = QrSheetStage.Authorizing
        scope.launch {
            when (val res = portalSession.authorizePortalQr(rawText)) {
                is PortalQrScanResult.ReadyToConfirm -> {
                    stage = QrSheetStage.ReadyToConfirm(
                        uuid = res.uuid,
                        landedUrl = res.landedUrl,
                        landedHtml = res.landedHtml,
                        confirmSpec = res.confirmSpec,
                    )
                }
                is PortalQrScanResult.NotLoggedIn -> stage = QrSheetStage.Error(res.message)
                is PortalQrScanResult.NetworkError -> stage = QrSheetStage.Error(res.message)
                is PortalQrScanResult.Error -> stage = QrSheetStage.Error(res.message)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.Default) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.let(::decodeQrFromBitmap)
                    }
                }.getOrNull()
            }
            if (decoded.isNullOrBlank()) {
                ToastManager.show("未在所选图片中识别到二维码")
            } else {
                scanLock.set(true)
                handleQrPayload(decoded)
            }
        }
    }

    fun resetToScan() {
        scanLock.set(false)
        hiddenWebReady = false
        hiddenWebConfirmed = false
        stage = QrSheetStage.Scanning
    }

    val displayName = remember(bindingState, userProfile) {
        val studentId = (bindingState as? PortalBindingState.Bound)?.bundle?.studentId.orEmpty()
        userProfile?.name?.ifBlank { studentId } ?: studentId.ifBlank { "统一门户账号" }
    }
    val displaySub = remember(bindingState, userProfile) {
        val studentId = (bindingState as? PortalBindingState.Bound)?.bundle?.studentId.orEmpty()
        listOfNotNull(
            studentId.takeIf { it.isNotBlank() }?.let { "学号 $it" },
            userProfile?.departmentName?.takeIf { it.isNotBlank() },
        ).joinToString(" · ").ifBlank { "authserver.nuist.edu.cn" }
    }
    val avatarInitial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = show,
        title = when (stage) {
            QrSheetStage.Scanning -> "扫码登录电脑端"
            QrSheetStage.Authorizing -> "核验身份"
            is QrSheetStage.ReadyToConfirm -> "确认登录电脑端"
            is QrSheetStage.Confirmed -> "登录成功"
            is QrSheetStage.Error -> "扫码失败"
        },
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        if (!show) return@BlurBottomSheet
        val expanded = LocalBlurBottomSheetContentExpanded.current

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (expanded) Modifier.fillMaxHeight() else Modifier.height(500.dp)),
        ) {
            // 后台带真实尺寸的静默 WebView（被上层不透明原生界面完全遮盖，不露出白屏）
            val jsConfirmStage = (stage as? QrSheetStage.ReadyToConfirm)?.takeIf { it.confirmSpec == null }
            if (jsConfirmStage != null) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    Log.d("PortalQr", "hiddenWeb finished url=${url?.substringBefore('?')}")
                                    when {
                                        url?.contains("/qrCode/success", ignoreCase = true) == true -> {
                                            hiddenWebConfirmed = true
                                        }
                                        url?.contains("qrCodeLogin", ignoreCase = true) == true -> {
                                            hiddenWebReady = true
                                        }
                                    }
                                }
                            }
                            hiddenWebView = this
                            loadUrl(jsConfirmStage.landedUrl)
                        }
                    },
                    update = { hiddenWebView = it },
                )
            }

            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    (fadeIn(tween(260)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
                    )) togetherWith (fadeOut(tween(220)) + scaleOut(targetScale = 0.98f))
                },
                contentKey = { it::class },
                modifier = Modifier.fillMaxSize(),
                label = "qrSheetContentMorph",
            ) { current ->
                when (current) {
                    QrSheetStage.Scanning -> {
                        if (hasCameraPermission) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF0E0E10)),
                            ) {
                                // 摄像头铺满整个弹窗
                                QrCameraPreview(
                                    lifecycleOwner = lifecycleOwner,
                                    onCameraBound = { boundCamera = it },
                                    onQrDetected = { raw ->
                                        if (scanLock.compareAndSet(false, true)) {
                                            scope.launch { handleQrPayload(raw) }
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )

                                // 轻量聚焦框 + 往复扫描光条
                                QrSheetViewfinderOverlay(
                                    accentColor = NexioTheme.colorScheme.primary,
                                    modifier = Modifier.fillMaxSize(),
                                )

                                // 底部两个悬浮按钮：手电筒 + 相册选图（按 BlurBottomSheet 安全区补齐 statusBarTop + navBarBottom）
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(horizontal = 24.dp)
                                        .padding(bottom = statusBarTop + navBarBottom + 32.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val torchBg by animateColorAsState(
                                        targetValue = if (torchEnabled) NexioTheme.colorScheme.primary
                                        else Color.Black.copy(alpha = 0.56f),
                                        animationSpec = tween(200),
                                        label = "sheetTorchBg",
                                    )
                                    FloatingScannerActionButton(
                                        iconRes = R.drawable.electricity_24px,
                                        label = if (torchEnabled) "关手电" else "手电筒",
                                        containerColor = torchBg,
                                        onClick = {
                                            val next = !torchEnabled
                                            torchEnabled = next
                                            boundCamera?.cameraControl?.enableTorch(next)
                                        },
                                    )
                                    FloatingScannerActionButton(
                                        iconRes = R.drawable.image_24px,
                                        label = "相册选图",
                                        containerColor = Color.Black.copy(alpha = 0.56f),
                                        onClick = { galleryLauncher.launch("image/*") },
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(NexioTheme.colorScheme.surface)
                                    .padding(horizontal = 24.dp)
                                    .padding(top = 80.dp, bottom = navBarBottom + 24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(NexioTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = ImageVector.vectorResource(R.drawable.qr_code_scanner_24px),
                                        contentDescription = null,
                                        tint = NexioTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                NexioText(
                                    text = "需要相机权限进行扫码",
                                    style = NexioTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                NexioText(
                                    text = "用于扫描电脑端统一身份认证登录二维码，也可以直接从相册选图。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                NexioTextButton(
                                    text = "授予相机权限",
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    primary = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                NexioTextButton(
                                    text = "相册选图",
                                    onClick = { galleryLauncher.launch("image/*") },
                                    primary = false,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    QrSheetStage.Authorizing -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NexioTheme.colorScheme.surface)
                                .padding(horizontal = 24.dp)
                                .padding(top = 72.dp, bottom = navBarBottom + 24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(36.dp),
                                strokeWidth = 3.dp,
                                color = NexioTheme.colorScheme.primary,
                                trackColor = NexioTheme.colorScheme.primary.copy(alpha = 0.16f),
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            NexioText(
                                text = "正在核验身份…",
                                style = NexioTheme.textStyles.body1,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            NexioText(
                                text = "通过本机 Passkey 连接南信大统一身份认证",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    is QrSheetStage.ReadyToConfirm -> {
                        val spec = current.confirmSpec
                        val canConfirm = !current.submitting && (spec != null || hiddenWebReady)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NexioTheme.colorScheme.surface)
                                .padding(horizontal = 24.dp)
                                .padding(top = 80.dp, bottom = statusBarTop + navBarBottom + 24.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(NexioTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    NexioText(
                                        text = avatarInitial,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NexioTheme.colorScheme.primary,
                                    )
                                }
                                NexioText(
                                    text = displayName,
                                    style = NexioTheme.textStyles.title3,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = displaySub,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(NexioTheme.colorScheme.secondaryContainer)
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    NexioText(
                                        text = "登录目标 · authserver.nuist.edu.cn",
                                        fontSize = 11.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioTextButton(
                                    text = when {
                                        current.submitting -> "正在确认登录…"
                                        !canConfirm -> "准备确认中…"
                                        else -> "确认登录"
                                    },
                                    onClick = {
                                        stage = current.copy(submitting = true)
                                        scope.launch {
                                            if (spec != null) {
                                                when (val res = portalSession.confirmPortalQr(spec, current.landedUrl)) {
                                                    is PortalQrConfirmResult.Success -> {
                                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                        stage = QrSheetStage.Confirmed("电脑端已确认登录")
                                                    }
                                                    is PortalQrConfirmResult.Error -> {
                                                        stage = QrSheetStage.Error(res.message)
                                                    }
                                                }
                                            } else {
                                                hiddenWebConfirmed = false
                                                hiddenWebView?.evaluateJavascript(CLICK_QR_CONFIRM_JS) { result ->
                                                    Log.d("PortalQr", "confirmJs=$result")
                                                }
                                                var confirmed = false
                                                repeat(15) {
                                                    delay(150)
                                                    if (hiddenWebConfirmed) {
                                                        confirmed = true
                                                        return@repeat
                                                    }
                                                    val st = withContext(Dispatchers.IO) {
                                                        PortalQrHelper.fetchQrStatusSync(current.uuid)
                                                    }
                                                    if (st == "1") {
                                                        confirmed = true
                                                        return@repeat
                                                    }
                                                }
                                                if (confirmed) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                    stage = QrSheetStage.Confirmed("电脑端已确认登录")
                                                } else {
                                                    stage = QrSheetStage.Error("未检测到电脑端确认结果，请刷新电脑端二维码后重试")
                                                }
                                            }
                                        }
                                    },
                                    enabled = canConfirm,
                                    primary = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                NexioTextButton(
                                    text = "取消",
                                    onClick = onDismiss,
                                    enabled = !current.submitting,
                                    primary = false,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    is QrSheetStage.Confirmed -> {
                        LaunchedEffect(Unit) {
                            delay(1050)
                            onDismiss()
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NexioTheme.colorScheme.surface)
                                .padding(horizontal = 24.dp)
                                .padding(top = 72.dp, bottom = navBarBottom + 24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AnimatedCheckmarkBadge(
                                color = QrSuccessGreen,
                                modifier = Modifier.size(76.dp),
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            NexioText(
                                text = current.message,
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            NexioText(
                                text = "电脑浏览器正在自动跳转",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    is QrSheetStage.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NexioTheme.colorScheme.surface)
                                .padding(horizontal = 24.dp)
                                .padding(top = 72.dp, bottom = navBarBottom + 24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            NexioText(
                                text = "扫码登录未完成",
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.error,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            NexioText(
                                text = current.message,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(22.dp))
                            NexioTextButton(
                                text = "重新扫码",
                                onClick = { resetToScan() },
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingScannerActionButton(
    iconRes: Int,
    label: String,
    containerColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(22.dp))
            .background(containerColor)
            .pressSpringClickable(pressedScale = 0.94f, hapticOnClick = true, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(iconRes),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(17.dp),
        )
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = Color.White,
        )
    }
}

/**
 * 动态绘制的绿色圆环 + 顺滑路径描边「√」动效。
 */
@Composable
internal fun AnimatedCheckmarkBadge(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val circleScale = remember { Animatable(0.55f) }
    val checkProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        circleScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    LaunchedEffect(Unit) {
        delay(120)
        checkProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        )
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            scaleX = circleScale.value
            scaleY = circleScale.value
        },
    ) {
        val radius = size.minDimension / 2f
        drawCircle(
            color = color.copy(alpha = 0.14f),
            radius = radius,
        )
        drawCircle(
            color = color,
            radius = radius - 2.dp.toPx(),
            style = Stroke(width = 3.dp.toPx()),
        )

        val fullPath = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.67f)
            lineTo(size.width * 0.73f, size.height * 0.36f)
        }
        val measure = PathMeasure().apply { setPath(fullPath, false) }
        val drawn = Path()
        measure.getSegment(0f, measure.length * checkProgress.value, drawn, true)
        drawPath(
            path = drawn,
            color = color,
            style = Stroke(
                width = 4.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

@Composable
private fun QrSheetViewfinderOverlay(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "qrSheetScanLine")
    val scanProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "qrSheetLinePos",
    )

    Canvas(
        modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        val frameSize = 216.dp.toPx().coerceAtMost(size.minDimension * 0.62f)
        val left = (size.width - frameSize) / 2f
        val top = (size.height - frameSize) / 2f - 10.dp.toPx()
        val cornerRadius = 22.dp.toPx()

        drawRect(color = Color.Black.copy(alpha = 0.44f))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(frameSize, frameSize),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            blendMode = BlendMode.Clear,
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(left, top),
            size = Size(frameSize, frameSize),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = 1.dp.toPx()),
        )

        val strokeW = 3.dp.toPx()
        val seg = 20.dp.toPx()
        val inset = 1.dp.toPx()
        val r = left + frameSize
        val b = top + frameSize

        drawLine(accentColor, Offset(left + cornerRadius, top + inset), Offset(left + cornerRadius + seg, top + inset), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(left + inset, top + cornerRadius), Offset(left + inset, top + cornerRadius + seg), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(r - cornerRadius - seg, top + inset), Offset(r - cornerRadius, top + inset), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(r - inset, top + cornerRadius), Offset(r - inset, top + cornerRadius + seg), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(left + cornerRadius, b - inset), Offset(left + cornerRadius + seg, b - inset), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(left + inset, b - cornerRadius - seg), Offset(left + inset, b - cornerRadius), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(r - cornerRadius - seg, b - inset), Offset(r - cornerRadius, b - inset), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(r - inset, b - cornerRadius - seg), Offset(r - inset, b - cornerRadius), strokeW, StrokeCap.Round)

        val lineMargin = 18.dp.toPx()
        val scanY = top + lineMargin + (frameSize - lineMargin * 2) * scanProgress
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    accentColor.copy(alpha = 0.85f),
                    Color.White.copy(alpha = 0.95f),
                    accentColor.copy(alpha = 0.85f),
                    Color.Transparent,
                ),
                startX = left + lineMargin,
                endX = r - lineMargin,
            ),
            start = Offset(left + lineMargin, scanY),
            end = Offset(r - lineMargin, scanY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun PortalQrScanScreen(onBack: () -> Unit) {
    PortalQrScanBottomSheet(show = true, onDismiss = onBack)
}

@Composable
private fun QrCameraPreview(
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    onCameraBound: (Camera) -> Unit,
    onQrDetected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val reader = remember {
        MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener(
                {
                    runCatching {
                        val cameraProvider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { imageAnalysis ->
                                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                    decodeQrFromImageProxy(imageProxy, reader)?.let(onQrDetected)
                                    imageProxy.close()
                                }
                            }
                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis,
                        )
                        onCameraBound(camera)
                    }
                },
                ContextCompat.getMainExecutor(ctx),
            )
            previewView
        },
    )
}

private fun decodeQrFromImageProxy(image: ImageProxy, reader: MultiFormatReader): String? {
    val plane = image.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val data = ByteArray(buffer.remaining())
    buffer.get(data)
    val rowStride = plane.rowStride
    val width = image.width
    val height = image.height
    val yData = if (rowStride == width) {
        data
    } else {
        ByteArray(width * height).also { dst ->
            for (row in 0 until height) {
                val srcOffset = row * rowStride
                if (srcOffset + width <= data.size) {
                    System.arraycopy(data, srcOffset, dst, row * width, width)
                }
            }
        }
    }
    return try {
        val source = PlanarYUVLuminanceSource(yData, width, height, 0, 0, width, height, false)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap)?.text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
    }
}

private fun decodeQrFromBitmap(bitmap: Bitmap): String? {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
    }
    return try {
        val source = RGBLuminanceSource(width, height, pixels)
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))?.text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
    }
}

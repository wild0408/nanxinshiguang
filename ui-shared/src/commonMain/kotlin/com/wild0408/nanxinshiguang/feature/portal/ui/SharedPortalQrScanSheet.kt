package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.AnimatedCheckmarkBadge
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformHaptic
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalQrConfirmResult
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalQrConfirmSpec
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalQrHelper
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalQrScanResult
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalPasskeyBundle
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.qr_code_scanner_24px
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.vectorResource

private val SharedQrSuccessGreen = Color(0xFF2E9E5B)

private sealed interface SharedQrScanStage {
    data object Scanning : SharedQrScanStage
    data object Authorizing : SharedQrScanStage
    data class ReadyToConfirm(
        val uuid: String,
        val landedUrl: String,
        val landedHtml: String,
        val confirmSpec: KtorPortalQrConfirmSpec?,
        val submitting: Boolean = false,
    ) : SharedQrScanStage
    data class Confirmed(val message: String) : SharedQrScanStage
    data class Error(val message: String) : SharedQrScanStage
}

/**
 * 仅向 [KtorPortalSession] 提供当前已绑定凭据的最小仓库适配器（不落盘、不修改原凭据）。
 */
private class BoundPortalCredentialRepository(
    bundle: PortalPasskeyBundle,
) : PortalCredentialRepository {
    private val _state = MutableStateFlow<PortalBindingState>(PortalBindingState.Bound(bundle))
    override val state: StateFlow<PortalBindingState> = _state
    override val profile: StateFlow<PortalUserProfile?> = MutableStateFlow(null)
    override suspend fun load() = Unit
    override suspend fun save(bundle: PortalPasskeyBundle) {
        _state.value = PortalBindingState.Bound(bundle)
    }
    override suspend fun saveProfile(profile: PortalUserProfile) = Unit
    override suspend fun clear() {
        _state.value = PortalBindingState.Unbound
    }
}

/**
 * 当宿主尚未注入共享运行时会话时的兜底会话：复用共享 KtorPortalSession 与内存 CookieJar，
 * 仅以当前已绑定凭据完成一次扫码登录确认；不影响原运行时会话与持久化凭据。
 */
internal fun createStandalonePortalQrSession(bundle: PortalPasskeyBundle): KtorPortalSession =
    KtorPortalSession(repository = BoundPortalCredentialRepository(bundle))

/**
 * 跨平台扫码登录电脑端弹窗（Desktop / iOS / HarmonyOS 共用）：
 * - 调用平台相机扫码能力获取二维码文本；
 * - 解析校验后通过共享 [KtorPortalSession] 建立认证会话并展示待确认信息；
 * - 用户确认后调用共享确认接口，支持取消、失败重试与权限/相机不可用提示。
 */
@Composable
fun SharedPortalQrScanSheet(
    show: Boolean,
    portalState: PortalBindingState,
    profile: PortalUserProfile?,
    createSession: () -> KtorPortalSession?,
    onDismiss: () -> Unit,
    onConfirmed: () -> Unit = {},
) {
    val platformHost = LocalPlatformUiHost.current
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf<SharedQrScanStage>(SharedQrScanStage.Scanning) }
    var scanGeneration by remember { mutableIntStateOf(0) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var session by remember { mutableStateOf<KtorPortalSession?>(null) }

    fun cancelActiveJob() {
        activeJob?.cancel()
        activeJob = null
    }

    fun beginScan() {
        cancelActiveJob()
        scanGeneration += 1
        val generation = scanGeneration
        stage = SharedQrScanStage.Scanning
        val started = platformHost.scanQrCode { raw ->
            if (generation != scanGeneration) return@scanQrCode
            if (raw == null) {
                stage = SharedQrScanStage.Error(
                    "扫码已取消或相机不可用",
                )
                return@scanQrCode
            }
            if (KtorPortalQrHelper.extractNuistQrUuid(raw) == null) {
                ToastManager.show("请扫描南信大统一身份认证电脑端登录二维码")
                stage = SharedQrScanStage.Error("请扫描南信大统一身份认证电脑端登录二维码")
                return@scanQrCode
            }
            platformHost.performHaptic(PlatformHaptic.CONFIRM)
            stage = SharedQrScanStage.Authorizing
            activeJob = scope.launch {
                val resolvedSession = session
                    ?: runCatching { createSession() }.getOrNull()?.also { session = it }
                if (resolvedSession == null) {
                    stage = SharedQrScanStage.Error("统一门户会话不可用，请重试")
                    return@launch
                }
                val result = runCatching { resolvedSession.authorizePortalQr(raw) }.getOrElse { err ->
                    KtorPortalQrScanResult.NetworkError(err.message ?: "无法加载扫码确认页，请检查网络后重试")
                }
                if (generation != scanGeneration) return@launch
                when (result) {
                    is KtorPortalQrScanResult.ReadyToConfirm -> {
                        stage = SharedQrScanStage.ReadyToConfirm(
                            uuid = result.uuid,
                            landedUrl = result.landedUrl,
                            landedHtml = result.landedHtml,
                            confirmSpec = result.confirmSpec,
                        )
                    }
                    is KtorPortalQrScanResult.NotLoggedIn -> stage = SharedQrScanStage.Error(result.message)
                    is KtorPortalQrScanResult.NetworkError -> stage = SharedQrScanStage.Error(result.message)
                    is KtorPortalQrScanResult.Error -> stage = SharedQrScanStage.Error(result.message)
                }
            }
        }
        if (!started) {
            stage = SharedQrScanStage.Error(
                "无法启动相机扫码",
            )
        }
    }

    fun confirm(current: SharedQrScanStage.ReadyToConfirm) {
        if (current.submitting) return
        stage = current.copy(submitting = true)
        cancelActiveJob()
        val generation = scanGeneration
        activeJob = scope.launch {
            val resolvedSession = session
                ?: runCatching { createSession() }.getOrNull()?.also { session = it }
            if (resolvedSession == null) {
                stage = SharedQrScanStage.Error("统一门户会话不可用，请重试")
                return@launch
            }
            val spec = current.confirmSpec ?: KtorPortalQrHelper.buildQrConfirmSpec()
            val result = runCatching {
                resolvedSession.confirmPortalQr(spec, current.landedUrl)
            }.getOrElse { err ->
                KtorPortalQrConfirmResult.Error(err.message ?: "确认登录失败，请重试")
            }
            if (generation != scanGeneration) return@launch
            when (result) {
                is KtorPortalQrConfirmResult.Success -> {
                    platformHost.performHaptic(PlatformHaptic.CONFIRM)
                    onConfirmed()
                    stage = SharedQrScanStage.Confirmed(result.message.ifBlank { "已确认电脑端登录" })
                }
                is KtorPortalQrConfirmResult.Error -> stage = SharedQrScanStage.Error(result.message)
            }
        }
    }

    LaunchedEffect(show) {
        if (show) {
            session = null
            beginScan()
        } else {
            scanGeneration += 1
            cancelActiveJob()
            session = null
        }
    }

    val boundStudentId = (portalState as? PortalBindingState.Bound)?.bundle?.studentId.orEmpty()
    val displayName = profile?.name?.ifBlank { boundStudentId } ?: boundStudentId.ifBlank { "统一门户账号" }
    val displaySub = listOfNotNull(
        boundStudentId.takeIf { it.isNotBlank() }?.let { "学号 $it" },
        profile?.departmentName?.takeIf { it.isNotBlank() },
    ).joinToString(" · ").ifBlank { "authserver.nuist.edu.cn" }
    val avatarInitial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"

    val title = when (stage) {
        SharedQrScanStage.Scanning -> "扫码登录电脑端"
        SharedQrScanStage.Authorizing -> "核验身份"
        is SharedQrScanStage.ReadyToConfirm -> "确认登录电脑端"
        is SharedQrScanStage.Confirmed -> "登录成功"
        is SharedQrScanStage.Error -> "扫码登录未完成"
    }

    BlurBottomSheet(
        show = show,
        title = title,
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
        val scrollState = rememberScrollState()
        val safePadding = WindowInsets.safeDrawing.asPaddingValues()
        val direction = LocalLayoutDirection.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .desktopWheelScrollAndBounce()
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp + safePadding.calculateStartPadding(direction),
                    end = 16.dp + safePadding.calculateEndPadding(direction),
                    top = 68.dp + safePadding.calculateTopPadding(),
                    bottom = 36.dp + safePadding.calculateBottomPadding(),
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (val current = stage) {
                SharedQrScanStage.Scanning -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(NexioTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioIcon(
                                    imageVector = vectorResource(Res.drawable.qr_code_scanner_24px),
                                    contentDescription = null,
                                    tint = NexioTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            NexioText(
                                text = "等待扫描电脑端登录二维码",
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioTextButton(
                                text = "取消",
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                SharedQrScanStage.Authorizing -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator(size = 36.dp)
                            NexioText(
                                text = "正在核验身份…",
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = "通过本机通行密钥连接南信大统一身份认证",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                is SharedQrScanStage.ReadyToConfirm -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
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
                            Spacer(modifier = Modifier.height(4.dp))
                            NexioTextButton(
                                text = if (current.submitting) "正在确认登录…" else "确认登录",
                                onClick = { confirm(current) },
                                enabled = !current.submitting,
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            NexioTextButton(
                                text = "取消",
                                onClick = onDismiss,
                                enabled = !current.submitting,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                is SharedQrScanStage.Confirmed -> {
                    LaunchedEffect(Unit) {
                        delay(1_050L)
                        onDismiss()
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AnimatedCheckmarkBadge(
                                color = SharedQrSuccessGreen,
                                modifier = Modifier.size(72.dp),
                            )
                            Spacer(modifier = Modifier.height(14.dp))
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
                }

                is SharedQrScanStage.Error -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            NexioText(
                                text = "扫码登录未完成",
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.error,
                            )
                            NexioText(
                                text = current.message,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                textAlign = TextAlign.Center,
                            )
                            NexioTextButton(
                                text = "重新扫码",
                                onClick = { beginScan() },
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            NexioTextButton(
                                text = "关闭",
                                onClick = onDismiss,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

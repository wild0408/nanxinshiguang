package com.wild0408.nanxinshiguang.feature.portal.data

/** 统一门户原生登录方式。 */
enum class PortalLoginMethod {
    PASSWORD,
    SMS_CODE,
    QR_CODE,
}

data class NativeLoginInitState(
    val needCaptcha: Boolean,
    val captchaImageBytes: ByteArray?,
)

/** 短信动态码登录下发结果。 */
sealed interface NativeDynamicCodeSendResult {
    data class Sent(
        val cooldownSeconds: Int,
        val message: String,
    ) : NativeDynamicCodeSendResult

    data class Failed(
        val message: String,
        val needCaptcha: Boolean = false,
        val freshCaptchaBytes: ByteArray? = null,
    ) : NativeDynamicCodeSendResult
}

/** 扫码登录二维码会话。 */
data class NativeQrCodeSession(
    val uuid: String,
    val imageBytes: ByteArray,
)

/** 扫码登录轮询状态（对应 `/authserver/qrCode/getStatus.htl`）。 */
enum class NativeQrCodeStatus {
    /** 0：等待扫码 */
    WAITING,
    /** 2：已扫码，等待手机端确认 */
    SCANNED,
    /** 1：已确认，可提交登录 */
    CONFIRMED,
    /** 3：已失效，需重新拉取 */
    EXPIRED,
}

/** 多因素短信发送成功后的展示信息。 */
data class NativeMultiFactorCodeSent(
    val maskedMobile: String,
    val cooldownSeconds: Int,
    val message: String,
)

/** 多因素短信提交结果：通过后带回后续绑定流程的真实结局。 */
sealed interface NativeMultiFactorSubmitResult {
    /** 校验通过，并已继续执行 [NativeLoginOutcome] 描述的后续步骤 */
    data class Completed(val outcome: NativeLoginOutcome) : NativeMultiFactorSubmitResult

    /** 验证码错误/风控拒绝 */
    data class Rejected(val message: String) : NativeMultiFactorSubmitResult

    /** 网络异常，可原地重试 */
    data class NetworkError(val message: String) : NativeMultiFactorSubmitResult
}

/** 原生二次安全验证提交结果：通过后立即完成 Passkey 注册。 */
sealed interface NativeRecheckSubmitResult {
    /** 二次验证通过并已原生注册 Passkey */
    data class Bound(val bundle: PortalPasskeyBundle) : NativeRecheckSubmitResult

    /** 图形动态码或密码校验未通过，附带刷新后的最新验证码图片 */
    data class Rejected(val message: String, val freshCaptchaBytes: ByteArray?) : NativeRecheckSubmitResult

    /** 网络异常，可原地重试 */
    data class NetworkError(val message: String) : NativeRecheckSubmitResult
}

sealed interface NativeLoginOutcome {
    /** 全程原生完成登录与 Passkey 注册 */
    data class BoundNative(val bundle: PortalPasskeyBundle) : NativeLoginOutcome

    /** 已登录成功，需要原生二次图形验证（零 WebView，直接持图展示并原生提交） */
    data class NeedsNativeRecheck(val captchaImageBytes: ByteArray, val message: String) : NativeLoginOutcome

    /** 已登录成功，但非密码类二次校验或原生拉图失败：同步 Cookie 至 WebView 兜底 */
    data class NeedsWebRecheck(val targetUrl: String, val message: String) : NativeLoginOutcome

    /** 登录被拒（密码/验证码错误等），保留原生表单并刷新验证码 */
    data class Failed(val message: String, val captchaImageBytes: ByteArray?) : NativeLoginOutcome

    /** 遇到滑块/短信等网页风控挑战，建议切换 WebView 完成 */
    data class FallbackToWebView(val targetUrl: String, val message: String) : NativeLoginOutcome

    /**
     * 密码校验通过，但学校要求多因素校验（新设备/异常地点登录）。
     *
     * 命中 `/authserver/reAuthCheck/` 时返回；调用方应走原生短信校验后再重试绑定。
     * 与 [NeedsWebRecheck] 的区别：后者是安全页内的图形码校验，本项是 CAS 短信校验。
     */
    data class NeedsMultiFactor(val message: String) : NativeLoginOutcome

    /**
     * 短信多因素已通过且信任 Cookie 已落盘，但重登时服务端仍需图形登录验证码：
     * 回到原生登录页继续（保留已填账密与最新验证码），不落入网页兜底。
     */
    data class RetryNativeLogin(
        val message: String,
        val needCaptcha: Boolean,
        val captchaImageBytes: ByteArray?,
    ) : NativeLoginOutcome
}

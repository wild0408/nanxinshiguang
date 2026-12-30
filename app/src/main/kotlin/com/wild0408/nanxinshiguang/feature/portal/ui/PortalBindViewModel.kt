package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.account.AccountSessionCoordinator
import com.wild0408.nanxinshiguang.feature.portal.data.PortalPasskeyBundle
import com.wild0408.nanxinshiguang.feature.portal.data.NativeDynamicCodeSendResult
import com.wild0408.nanxinshiguang.feature.portal.data.NativeLoginInitState
import com.wild0408.nanxinshiguang.feature.portal.data.NativeLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.NativeMultiFactorCodeSent
import com.wild0408.nanxinshiguang.feature.portal.data.NativeMultiFactorSubmitResult
import com.wild0408.nanxinshiguang.feature.portal.data.NativeQrCodeSession
import com.wild0408.nanxinshiguang.feature.portal.data.NativeQrCodeStatus
import com.wild0408.nanxinshiguang.feature.portal.data.NativeRecheckSubmitResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalNativeBinder
import com.wild0408.nanxinshiguang.feature.portal.data.PortalProfileResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.resolvedAccountId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class PortalBindViewModel(
    private val repository: PortalCredentialRepository,
    private val portalSession: PortalSession,
    private val accountSessionCoordinator: AccountSessionCoordinator,
) : ViewModel() {

    private var nativeBinder = PortalNativeBinder()

    fun resetNativeBinder() {
        nativeBinder = PortalNativeBinder()
    }

    suspend fun prepareNativeForm(username: String): Result<NativeLoginInitState> =
        nativeBinder.prepare(username)

    suspend fun refreshCaptcha(): ByteArray? =
        nativeBinder.refreshCaptcha()

    suspend fun loginAndRegisterPasskey(
        username: String,
        password: String,
        captcha: String,
    ): NativeLoginOutcome = nativeBinder.loginAndRegisterPasskey(
        username = username,
        password = password,
        captcha = captcha,
    )

    suspend fun sendDynamicLoginCode(
        mobileOrUsername: String,
        captcha: String,
    ): NativeDynamicCodeSendResult = nativeBinder.sendDynamicLoginCode(
        mobileOrUsername = mobileOrUsername,
        captcha = captcha,
    )

    suspend fun loginWithDynamicCodeAndRegisterPasskey(
        mobileOrUsername: String,
        dynamicCode: String,
        captcha: String,
    ): NativeLoginOutcome = nativeBinder.loginWithDynamicCodeAndRegisterPasskey(
        mobileOrUsername = mobileOrUsername,
        dynamicCode = dynamicCode,
        captcha = captcha,
    )

    suspend fun fetchQrCode(previousUuid: String? = null): Result<NativeQrCodeSession> =
        nativeBinder.fetchQrCode(previousUuid)

    suspend fun checkQrCodeStatus(uuid: String): Result<NativeQrCodeStatus> =
        nativeBinder.checkQrCodeStatus(uuid)

    suspend fun loginWithQrCodeAndRegisterPasskey(uuid: String): NativeLoginOutcome =
        nativeBinder.loginWithQrCodeAndRegisterPasskey(uuid)

    suspend fun sendMultiFactorCode(): Result<NativeMultiFactorCodeSent> =
        try {
            Result.success(nativeBinder.sendMultiFactorCode())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    suspend fun submitMultiFactorCode(
        code: String,
        trustDevice: Boolean,
        retryUsername: String,
        retryPassword: String,
    ): NativeMultiFactorSubmitResult = nativeBinder.submitMultiFactorCode(
        code = code,
        trustDevice = trustDevice,
        retryUsername = retryUsername,
        retryPassword = retryPassword,
    )

    suspend fun refreshRecheckCaptcha(): ByteArray? =
        nativeBinder.refreshRecheckCaptcha()

    suspend fun submitNativeRecheck(
        password: String,
        captcha: String,
    ): NativeRecheckSubmitResult = nativeBinder.submitNativeRecheck(
        password = password,
        captcha = captcha,
    )

    fun syncSessionToWebView() {
        nativeBinder.syncSessionToWebView()
    }

    private suspend fun saveBoundBundle(bundle: PortalPasskeyBundle) {
        if (repository.state.value is PortalBindingState.Loading) {
            repository.load()
        }
        val previousAccountId = (repository.state.value as? PortalBindingState.Bound)
            ?.bundle
            ?.resolvedAccountId()
        if (previousAccountId != null && accountSessionCoordinator.activeAccountId.value == null) {
            accountSessionCoordinator.onAccountBound(previousAccountId)
        }
        repository.save(bundle)
        bundle.resolvedAccountId()?.let { newAccountId ->
            accountSessionCoordinator.onAccountBound(newAccountId)
        }
    }

    /**
     * 持久化原生绑定得到的 Passkey，并在后台并行同步用户资料。
     * 运行在 [viewModelScope]，避免底部弹窗关闭后资料同步被提前取消。
     */
    fun completeNativeBind(
        bundle: PortalPasskeyBundle,
        onSaved: () -> Unit,
    ) {
        viewModelScope.launch {
            saveBoundBundle(bundle)
            onSaved()
            val profileResult = try {
                portalSession.fetchUserProfile(force = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (profileResult is PortalProfileResult.Success) {
                repository.saveProfile(profileResult.profile)
            }
        }
    }

    /**
     * 持久化网页回退流程注册的 Passkey 并同步用户资料；
     * 返回非空字符串表示资料同步阶段的非致命提示。
     */
    suspend fun saveWebPasskeyBundle(bundle: PortalPasskeyBundle): String? {
        saveBoundBundle(bundle)
        return when (val result = portalSession.fetchUserProfile(force = true)) {
            is PortalProfileResult.Success -> {
                repository.saveProfile(result.profile)
                null
            }
            is PortalProfileResult.NotLoggedIn -> "绑定成功，暂无法读取身份信息"
            is PortalProfileResult.NetworkError -> "绑定成功，网络异常未同步身份"
            is PortalProfileResult.Error -> "绑定成功，身份信息读取失败"
        }
    }

    suspend fun verifyCredential(): PortalLoginResult = portalSession.verifyCredential()
}

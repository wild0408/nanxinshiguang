package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.portal.data.PortalQrConfirmResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalQrConfirmSpec
import com.wild0408.nanxinshiguang.feature.portal.data.PortalQrHelper
import com.wild0408.nanxinshiguang.feature.portal.data.PortalQrScanResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.KoinViewModel

sealed interface QrSheetStage {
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

@KoinViewModel
class PortalQrScanViewModel(
    private val portalSession: PortalSession,
    private val credentialRepo: PortalCredentialRepository,
) : ViewModel() {

    val bindingState: StateFlow<PortalBindingState> = credentialRepo.state
    val userProfile: StateFlow<PortalUserProfile?> = credentialRepo.profile

    private val _stage = MutableStateFlow<QrSheetStage>(QrSheetStage.Scanning)
    val stage: StateFlow<QrSheetStage> = _stage.asStateFlow()

    private var activeJob: Job? = null

    fun resetToScan() {
        activeJob?.cancel()
        activeJob = null
        _stage.value = QrSheetStage.Scanning
    }

    fun cancelPending() {
        activeJob?.cancel()
        activeJob = null
    }

    fun authorizeQr(rawText: String) {
        activeJob?.cancel()
        _stage.value = QrSheetStage.Authorizing
        activeJob = viewModelScope.launch {
            when (val res = portalSession.authorizePortalQr(rawText)) {
                is PortalQrScanResult.ReadyToConfirm -> {
                    _stage.value = QrSheetStage.ReadyToConfirm(
                        uuid = res.uuid,
                        landedUrl = res.landedUrl,
                        landedHtml = res.landedHtml,
                        confirmSpec = res.confirmSpec,
                    )
                }
                is PortalQrScanResult.NotLoggedIn -> _stage.value = QrSheetStage.Error(res.message)
                is PortalQrScanResult.NetworkError -> _stage.value = QrSheetStage.Error(res.message)
                is PortalQrScanResult.Error -> _stage.value = QrSheetStage.Error(res.message)
            }
        }
    }

    fun confirmQrNative(
        current: QrSheetStage.ReadyToConfirm,
        spec: PortalQrConfirmSpec,
        onConfirmed: () -> Unit,
    ) {
        activeJob?.cancel()
        _stage.value = current.copy(submitting = true)
        activeJob = viewModelScope.launch {
            when (val res = portalSession.confirmPortalQr(spec, current.landedUrl)) {
                is PortalQrConfirmResult.Success -> {
                    onConfirmed()
                    _stage.value = QrSheetStage.Confirmed("电脑端已确认登录")
                }
                is PortalQrConfirmResult.Error -> {
                    _stage.value = QrSheetStage.Error(res.message)
                }
            }
        }
    }

    fun confirmQrViaWebPoll(
        current: QrSheetStage.ReadyToConfirm,
        isWebConfirmed: () -> Boolean,
        onConfirmed: () -> Unit,
    ) {
        activeJob?.cancel()
        _stage.value = current.copy(submitting = true)
        activeJob = viewModelScope.launch {
            var confirmed = false
            for (attempt in 0 until 15) {
                delay(150)
                if (isWebConfirmed()) {
                    confirmed = true
                    break
                }
                val st = withContext(Dispatchers.IO) {
                    PortalQrHelper.fetchQrStatusSync(current.uuid)
                }
                if (st == "1") {
                    confirmed = true
                    break
                }
            }
            if (confirmed) {
                onConfirmed()
                _stage.value = QrSheetStage.Confirmed("电脑端已确认登录")
            } else {
                _stage.value = QrSheetStage.Error("未检测到电脑端确认结果，请刷新电脑端二维码后重试")
            }
        }
    }
}

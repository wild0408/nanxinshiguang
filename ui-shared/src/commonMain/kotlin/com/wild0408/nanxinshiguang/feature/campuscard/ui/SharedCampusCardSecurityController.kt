package com.wild0408.nanxinshiguang.feature.campuscard.ui

import com.wild0408.nanxinshiguang.app.CampusServices
import com.wild0408.nanxinshiguang.app.friendlyErrorMessage
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierPayMethod
import com.wild0408.nanxinshiguang.feature.campuscard.data.SecureNumberKeyboard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private enum class KeyboardPurpose {
    UNLOST_CARD,
    CASHIER_PAY,
}

/**
 * 校园一卡通安全操作与安全键盘控制器（挂失 / 解挂 / 消费限额 / 支付密码输入）。
 */
internal class SharedCampusCardSecurityController(
    private val scope: CoroutineScope,
    private val services: CampusServices,
    private val getState: () -> CampusCardUiState,
    private val setState: (CampusCardUiState) -> Unit,
    private val onRefreshAll: () -> Unit,
    private val onExecuteCashierPay: (orderId: String, method: CashierPayMethod, encodedPassword: String) -> Unit,
) {
    private val api get() = services.runtime.campusCardApi
    private var keyboardJob: Job? = null
    private var keyboardPurpose: KeyboardPurpose = KeyboardPurpose.UNLOST_CARD

    private fun update(transform: (CampusCardUiState) -> CampusCardUiState) {
        setState(transform(getState()))
    }

    private suspend fun <T> withCard(block: suspend (String) -> T): T = services.withCard(block)

    private suspend fun facadeLostCard(account: String): String = withCard { api.lostCard(it, account) }

    private suspend fun facadeUnlostCard(account: String, encodedPassword: String?): String =
        withCard { api.unlostCard(it, account, encodedPassword) }

    private suspend fun facadeModifyPayLimit(
        account: String,
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
    ): String = withCard { token ->
        api.modifyPayLimit(
            token = token,
            account = account,
            accType = accType,
            dayCostLimitYuan = dayCostLimitYuan,
            singleLimitYuan = singleLimitYuan,
            nonPwdLimitYuan = nonPwdLimitYuan,
        )
    }

    private suspend fun facadeSecureKeyboard(): SecureNumberKeyboard =
        withCard { api.getSecureNumberKeyboard(it) }

    fun lostCard() {
        val account = getState().card?.account ?: return
        scope.launch {
            update { it.copy(actionLoading = true) }
            try {
                val msg = facadeLostCard(account)
                update { it.copy(actionLoading = false, toastMessage = msg) }
                onRefreshAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                update { it.copy(actionLoading = false, toastMessage = friendlyErrorMessage(e, "挂失失败")) }
            }
        }
    }

    fun openUnlostKeyboard() {
        keyboardPurpose = KeyboardPurpose.UNLOST_CARD
        openSecureKeyboard(
            title = "输入校园卡密码解挂",
            subtitle = "请点击下方安全键盘输入 6 位查询密码",
        )
    }

    fun openCashierPayKeyboard(title: String, subtitle: String) {
        keyboardPurpose = KeyboardPurpose.CASHIER_PAY
        openSecureKeyboard(title = title, subtitle = subtitle)
    }

    private fun openSecureKeyboard(title: String, subtitle: String) {
        update {
            it.copy(
                keyboardDialog = SecureKeyboardDialogState(
                    visible = true,
                    title = title,
                    subtitle = subtitle,
                    loading = true,
                ),
            )
        }
        reloadSecureKeyboard()
    }

    fun reloadSecureKeyboard() {
        keyboardJob?.cancel()
        keyboardJob = scope.launch {
            update {
                it.copy(keyboardDialog = it.keyboardDialog.copy(loading = true, inputMapped = "", error = null))
            }
            try {
                val kb = facadeSecureKeyboard()
                update { it.copy(keyboardDialog = it.keyboardDialog.copy(loading = false, keyboard = kb)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                update {
                    it.copy(
                        keyboardDialog = it.keyboardDialog.copy(
                            loading = false,
                            error = friendlyErrorMessage(e, "安全键盘加载失败"),
                        ),
                    )
                }
            }
        }
    }

    fun dismissSecureKeyboard() {
        update { it.copy(keyboardDialog = SecureKeyboardDialogState()) }
    }

    fun onSecureKeyClick(index: Int) {
        val dlg = getState().keyboardDialog
        if (dlg.submitting || dlg.loading) return
        val kb = dlg.keyboard ?: return
        val mapped = kb.charAt(index) ?: return
        if (dlg.inputMapped.length >= 6) return
        val updated = dlg.inputMapped + mapped
        update { it.copy(keyboardDialog = it.keyboardDialog.copy(inputMapped = updated, error = null)) }
        if (updated.length == 6) {
            submitSecureKeyboardPassword(kb.encodePassword(updated))
        }
    }

    fun onSecureKeyBackspace() {
        val dlg = getState().keyboardDialog
        if (dlg.submitting || dlg.inputMapped.isEmpty()) return
        update {
            it.copy(keyboardDialog = it.keyboardDialog.copy(inputMapped = dlg.inputMapped.dropLast(1)))
        }
    }

    private fun submitSecureKeyboardPassword(encodedPassword: String) {
        scope.launch {
            update { it.copy(keyboardDialog = it.keyboardDialog.copy(submitting = true, error = null)) }
            when (keyboardPurpose) {
                KeyboardPurpose.UNLOST_CARD -> {
                    val account = getState().card?.account ?: return@launch
                    try {
                        val msg = facadeUnlostCard(account, encodedPassword)
                        update {
                            it.copy(
                                keyboardDialog = SecureKeyboardDialogState(),
                                toastMessage = msg,
                            )
                        }
                        onRefreshAll()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        update {
                            it.copy(
                                keyboardDialog = it.keyboardDialog.copy(
                                    submitting = false,
                                    inputMapped = "",
                                    error = friendlyErrorMessage(e, "密码错误或解挂失败"),
                                ),
                            )
                        }
                        reloadSecureKeyboard()
                    }
                }

                KeyboardPurpose.CASHIER_PAY -> {
                    val sheet = getState().rechargeSheet
                    val order = sheet.orderInfo ?: return@launch
                    val method = sheet.selectedPayMethod ?: return@launch
                    update { it.copy(keyboardDialog = SecureKeyboardDialogState()) }
                    onExecuteCashierPay(order.orderId, method, encodedPassword)
                }
            }
        }
    }

    fun modifyPayLimit(
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
        onSuccess: () -> Unit,
    ) {
        val account = getState().card?.account ?: return
        scope.launch {
            update { it.copy(actionLoading = true) }
            try {
                val msg = facadeModifyPayLimit(
                    account = account,
                    accType = accType,
                    dayCostLimitYuan = dayCostLimitYuan,
                    singleLimitYuan = singleLimitYuan,
                    nonPwdLimitYuan = nonPwdLimitYuan,
                )
                update { it.copy(actionLoading = false, toastMessage = msg) }
                onSuccess()
                onRefreshAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                update { it.copy(actionLoading = false, toastMessage = friendlyErrorMessage(e, "限额修改失败")) }
            }
        }
    }

    fun onCleared() {
        keyboardJob?.cancel()
    }
}

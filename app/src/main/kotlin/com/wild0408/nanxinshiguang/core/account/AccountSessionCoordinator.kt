package com.wild0408.nanxinshiguang.core.account

import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummaryRepository
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardRepository
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleRepository
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRepository
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditRepository
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreRepository
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.annotation.Single

/**
 * 统一账号会话治理协调器。
 *
 * 负责维护全局 [accountEpoch] 与 [activeAccountId]，并在跨账号切换或显式解绑时统一通知所有
 * [AccountScopedStore]：
 * - 首次绑定或同账号重新绑定：保留所有缓存且不递增 [accountEpoch]；
 * - 跨账号切换（含解绑旧账号后绑定不同新账号）：递增 [accountEpoch] 并通知每个 store 清理旧账号数据；
 * - 显式解绑：递增 [accountEpoch]、清空 [activeAccountId] 并通知每个 store 清理敏感/内存状态；
 * - 单个 store 抛出异常时按 store 隔离并通过 [AppLog.w] 记录，不阻塞其余 store 清理。
 */
open class AccountSessionCoordinator internal constructor(
    private val stores: List<AccountScopedStore>,
) {
    private val transitionMutex = Mutex()

    private val _accountEpoch = MutableStateFlow(0L)
    val accountEpoch: StateFlow<Long> = _accountEpoch.asStateFlow()

    private val _activeAccountId = MutableStateFlow<String?>(null)
    val activeAccountId: StateFlow<String?> = _activeAccountId.asStateFlow()

    /**
     * 记录本进程内最近一次绑定过的账号，用于在「解绑 A -> 绑定不同账号 B」时识别跨账号切换，
     * 同时在「解绑 A -> 重绑同一账号 A」时保留按账号隔离的本地缓存。
     */
    private var lastBoundAccountId: String? = null

    /**
     * 账号绑定或重新绑定成功后调用。
     */
    suspend fun onAccountBound(studentId: String) {
        val normalized = studentId.trim()
        if (normalized.isEmpty()) return

        transitionMutex.withLock {
            val previousActive = _activeAccountId.value
            val previousAccount = previousActive ?: lastBoundAccountId

            if (previousAccount != null && previousAccount != normalized) {
                val nextEpoch = _accountEpoch.value + 1L
                _accountEpoch.value = nextEpoch
                _activeAccountId.value = normalized
                lastBoundAccountId = normalized
                AppLog.i(TAG, "Account switched; epoch=$nextEpoch, notifying ${stores.size} stores")
                notifyStores(action = "onAccountSwitched") { store ->
                    store.onAccountSwitched(previousAccountId = previousAccount, newAccountId = normalized)
                }
            } else {
                _activeAccountId.value = normalized
                lastBoundAccountId = normalized
                if (previousActive == null) {
                    AppLog.d(TAG, "Account bound without switch; caches preserved (epoch=${_accountEpoch.value})")
                } else {
                    AppLog.d(TAG, "Same-account rebind detected; caches preserved (epoch=${_accountEpoch.value})")
                }
            }
        }
    }

    /**
     * 用户显式解绑统一门户账号后调用。
     */
    suspend fun onAccountUnbound() {
        transitionMutex.withLock {
            val nextEpoch = _accountEpoch.value + 1L
            _accountEpoch.value = nextEpoch
            _activeAccountId.value = null
            AppLog.i(TAG, "Account unbound; epoch=$nextEpoch, notifying ${stores.size} stores")
            notifyStores(action = "onAccountUnbound") { store ->
                store.onAccountUnbound()
            }
        }
    }

    private suspend fun notifyStores(
        action: String,
        block: suspend (AccountScopedStore) -> Unit,
    ) {
        for (store in stores) {
            try {
                block(store)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.w(TAG, "AccountScopedStore '${store.storeName}' failed during $action", e)
            }
        }
    }

    private companion object {
        const val TAG = "AccountSessionCoord"
    }
}

/**
 * Koin 装配入口：显式注入全部 6 个账号作用域仓库，避免反射或隐式服务定位器。
 */
@Single(binds = [AccountSessionCoordinator::class])
class DefaultAccountSessionCoordinator(
    examScheduleRepository: ExamScheduleRepository,
    innovationCreditRepository: InnovationCreditRepository,
    academicSummaryRepository: AcademicSummaryRepository,
    gradeRepository: GradeRepository,
    campusCardRepository: CampusCardRepository,
    laborScoreRepository: LaborScoreRepository,
) : AccountSessionCoordinator(
    stores = listOf(
        examScheduleRepository,
        innovationCreditRepository,
        academicSummaryRepository,
        gradeRepository,
        campusCardRepository,
        laborScoreRepository,
    ),
)

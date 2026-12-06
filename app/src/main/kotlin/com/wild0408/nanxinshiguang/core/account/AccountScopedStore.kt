package com.wild0408.nanxinshiguang.core.account

/**
 * 账号作用域存储契约。
 *
 * 所有按统一身份认证账号隔离的本地缓存/仓库实现该接口，由 [AccountSessionCoordinator]
 * 在跨账号切换或显式解绑时统一治理，避免旧账号的敏感业务数据泄漏到新账号，同时在同账号重新绑定时
 * 完整保留本地缓存（延续 commit `3b159db` 的重绑缓存语义）。
 */
interface AccountScopedStore {
    /** 用于日志与诊断的稳定存储标识。 */
    val storeName: String

    /**
     * 当绑定账号发生变化时回调。
     *
     * 实现方必须严格遵守：当 `previousAccountId == newAccountId`（同账号重绑）时保留全部缓存；
     * 当切换到不同账号（`previousAccountId != newAccountId`）时清理旧账号数据与内存态。
     */
    suspend fun onAccountSwitched(previousAccountId: String?, newAccountId: String)

    /**
     * 当用户显式解绑/退出登录时回调。
     *
     * 清理敏感凭据与账号作用域状态，确保未绑定状态下不会暴露上一个账号的数据，
     * 同时不破坏同账号重新绑定时的预期缓存恢复流程。
     */
    suspend fun onAccountUnbound()
}

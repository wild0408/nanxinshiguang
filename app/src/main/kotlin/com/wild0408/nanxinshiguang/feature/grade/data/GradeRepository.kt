package com.wild0408.nanxinshiguang.feature.grade.data

import com.wild0408.nanxinshiguang.core.account.AccountScopedStore
import com.wild0408.nanxinshiguang.core.storage.db.main.GradeDao
import com.wild0408.nanxinshiguang.core.storage.db.main.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.Single

@Single
class GradeRepository(private val gradeDao: GradeDao) : AccountScopedStore {
    override val storeName: String = "GradeRepository"

    fun observeAll(): Flow<List<GradeRecord>> = gradeDao.observeAll().map { rows -> rows.map { it.toModel() } }

    suspend fun replaceAll(records: List<GradeRecord>) {
        gradeDao.replaceAll(records.map { it.toEntity() })
    }

    suspend fun clearAll() {
        val semesters = gradeDao.observeAll().first().map { it.semester }.distinct()
        semesters.forEach { gradeDao.deleteSemester(it) }
    }

    override suspend fun onAccountSwitched(previousAccountId: String?, newAccountId: String) {
        if (previousAccountId == newAccountId) return
        clearAll()
    }

    override suspend fun onAccountUnbound() {
        // 保留 Room 中已同步的成绩记录，确保用户解绑后重绑同一账号时离线不丢失历史成绩；
        // 若后续绑定了不同账号，AccountSessionCoordinator 会触发 onAccountSwitched 清理旧账号成绩。
    }
}

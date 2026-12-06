package com.wild0408.nanxinshiguang.core.storage.db.main

import androidx.room3.Dao
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem

@Entity(
    tableName = "campus_card_bills",
    primaryKeys = ["studentId", "account", "filterKey", "orderId"],
)
data class CampusCardBillEntity(
    val studentId: String,
    val account: String,
    val filterKey: String,
    val orderId: String,
    val resume: String,
    val tranAmtFen: Long,
    val isIncome: Boolean,
    val payName: String,
    val jnDateTime: String,
    val effectDate: String,
    val remark: String,
    val fromAccount: String,
    val toAccount: String,
    val posCode: String,
    val cardBalanceFen: Long?,
)

@Entity(
    tableName = "campus_card_sync_state",
    primaryKeys = ["studentId", "account", "filterKey"],
)
data class CampusCardSyncStateEntity(
    val studentId: String,
    val account: String,
    val filterKey: String,
    val total: Int,
    val nextPage: Int,
    val lastSuccessfulSyncAt: Long,
    val expensesFen: Long,
    val incomeFen: Long,
)

@Dao
abstract class CampusCardCacheDao {
    @Query(
        "SELECT * FROM campus_card_bills " +
            "WHERE studentId = :studentId AND account = :account AND filterKey = :key " +
            "ORDER BY jnDateTime DESC, effectDate DESC, orderId DESC"
    )
    abstract suspend fun loadBills(
        studentId: String,
        account: String,
        key: String,
    ): List<CampusCardBillEntity>

    @Query(
        "SELECT * FROM campus_card_sync_state " +
            "WHERE studentId = :studentId AND account = :account AND filterKey = :key"
    )
    abstract suspend fun getSyncState(
        studentId: String,
        account: String,
        key: String,
    ): CampusCardSyncStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertBills(items: List<CampusCardBillEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertSyncState(state: CampusCardSyncStateEntity)

    @Query("DELETE FROM campus_card_bills WHERE studentId != :studentId")
    abstract suspend fun deleteBillsForOtherStudents(studentId: String)

    @Query("DELETE FROM campus_card_sync_state WHERE studentId != :studentId")
    abstract suspend fun deleteSyncStatesForOtherStudents(studentId: String)

    @Query("DELETE FROM campus_card_bills")
    abstract suspend fun clearBills()

    @Query("DELETE FROM campus_card_sync_state")
    abstract suspend fun clearSyncStates()

    @Transaction
    open suspend fun save(items: List<CampusCardBillEntity>, state: CampusCardSyncStateEntity) {
        if (items.isNotEmpty()) upsertBills(items)
        upsertSyncState(state)
    }

    @Transaction
    open suspend fun clearExceptStudent(studentId: String) {
        deleteBillsForOtherStudents(studentId)
        deleteSyncStatesForOtherStudents(studentId)
    }

    @Transaction
    open suspend fun clear() {
        clearBills()
        clearSyncStates()
    }
}

fun CampusCardBillEntity.toBill() = CampusCardBillItem(
    orderId, resume, tranAmtFen, isIncome, payName, jnDateTime, effectDate,
    remark, fromAccount, toAccount, posCode, cardBalanceFen,
)

fun CampusCardBillItem.toCache(studentId: String, account: String, key: String) = CampusCardBillEntity(
    studentId, account, key, orderId, resume, tranAmtFen, isIncome, payName, jnDateTime, effectDate,
    remark, fromAccount, toAccount, posCode, cardBalanceFen,
)

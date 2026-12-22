package com.wild0408.nanxinshiguang.feature.express.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ExpressRepositoryTest {

    private class FakeSmsReader(
        var granted: Boolean = true,
        var messages: List<RawSmsMessage> = emptyList(),
    ) : ExpressSmsReader {
        override fun hasReadPermission(): Boolean = granted
        override suspend fun readInboxSince(sinceMillis: Long, maxCount: Int): ExpressSmsReadResult {
            if (!granted) return ExpressSmsReadResult.PermissionDenied
            return ExpressSmsReadResult.Success(
                messages.filter { it.receivedAtMillis >= sinceMillis }.take(maxCount),
            )
        }
    }

    private fun testDispatchers(): AppDispatchers = object : AppDispatchers {
        override val io = Dispatchers.Unconfined
        override val default = Dispatchers.Unconfined
        override val main = Dispatchers.Unconfined
    }

    @Test
    fun syncFromSms_parsesDeduplicatesPreservesPickedUpAndDismissed() = runBlocking {
        val tempDir = createTempDirectory("express_repo_test").toFile()
        try {
            val baseTime = 1_760_000_000_000L
            val reader = FakeSmsReader(
                messages = listOf(
                    RawSmsMessage(
                        id = 101L,
                        sender = "10690001",
                        body = "【圆通快递】尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件",
                        receivedAtMillis = baseTime - 3_600_000L,
                    ),
                    RawSmsMessage(
                        id = 102L,
                        sender = "10690002",
                        body = "【妈妈驿站】取货码凭取件码626377至盘城镇南信大气象谷驿站4号柜取件。有疑问联系快递员",
                        receivedAtMillis = baseTime - 1_800_000L,
                    ),
                    RawSmsMessage(
                        id = 103L,
                        sender = "10690003",
                        body = "【支付宝】验证码123456，切勿泄露。",
                        receivedAtMillis = baseTime - 600_000L,
                    ),
                ),
            )

            val repo = ExpressRepository(
                smsReader = reader,
                filesDir = tempDir.toOkioPath(),
                dispatchers = testDispatchers(),
            ).apply {
                clockMillis = { baseTime }
            }

            // 初次同步：识别 2 条，忽略验证码短信
            val firstSync = repo.syncFromSms()
            val firstSuccess = assertIs<ExpressSyncResult.Success>(firstSync)
            assertEquals(3, firstSuccess.summary.scannedSmsCount)
            assertEquals(2, firstSuccess.summary.matchedParcelCount)
            assertEquals(2, firstSuccess.summary.newlyAddedCount)
            assertEquals(2, repo.state.value.pendingCount)

            // 标记第一条为已取件，删除第二条
            val parcelA = repo.state.value.parcels.first { it.pickupCode == "213-1-7599" }
            val parcelB = repo.state.value.parcels.first { it.pickupCode == "626377" }
            repo.togglePickedUp(parcelA.id)
            repo.deleteParcel(parcelB.id)
            assertEquals(0, repo.state.value.pendingCount)
            assertEquals(1, repo.state.value.pickedUpParcels.size)

            // 再次同步相同短信：已取件状态保持不变，已删除的不会复活
            val secondSync = repo.syncFromSms()
            val secondSuccess = assertIs<ExpressSyncResult.Success>(secondSync)
            assertEquals(0, secondSuccess.summary.newlyAddedCount)
            assertEquals(1, repo.state.value.parcels.size)
            assertTrue(repo.state.value.parcels.first().isPickedUp)

            // 持久化重开验证
            val reopened = ExpressRepository(
                smsReader = reader,
                filesDir = tempDir.toOkioPath(),
                dispatchers = testDispatchers(),
            ).apply {
                clockMillis = { baseTime }
            }
            reopened.ensureLoaded()
            assertEquals(1, reopened.state.value.parcels.size)
            assertEquals("213-1-7599", reopened.state.value.parcels.first().pickupCode)
            assertTrue(reopened.state.value.parcels.first().isPickedUp)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun importFromSmsText_andManualAdd_deduplicatesAgainstSmsSync() = runBlocking {
        val tempDir = createTempDirectory("express_import_test").toFile()
        try {
            val baseTime = 1_760_000_000_000L
            val smsBody = "【驿小哥】您好，您的中通快递3120已到南信大东苑文德楼驿站，可凭53-5-8238到店南京信息工程大学文德楼店提取。"
            val reader = FakeSmsReader(
                messages = listOf(
                    RawSmsMessage(
                        id = 201L,
                        sender = "10690009",
                        body = smsBody,
                        receivedAtMillis = baseTime - 10_000L,
                    ),
                ),
            )

            val repo = ExpressRepository(
                smsReader = reader,
                filesDir = tempDir.toOkioPath(),
                dispatchers = testDispatchers(),
            ).apply {
                clockMillis = { baseTime }
            }

            // 用户先手动粘贴导入
            val import1 = repo.importFromSmsText(smsBody)
            assertEquals(1, import1.matchedCount)
            assertEquals(1, import1.addedCount)
            assertEquals(0, import1.duplicateCount)

            // 重复粘贴不会重复添加
            val import2 = repo.importFromSmsText(smsBody)
            assertEquals(1, import2.matchedCount)
            assertEquals(0, import2.addedCount)
            assertEquals(1, import2.duplicateCount)

            // 随后同步真实短信：按内容指纹自动合并升级 smsId，不产生重复卡片
            val sync = assertIs<ExpressSyncResult.Success>(repo.syncFromSms())
            assertEquals(0, sync.summary.newlyAddedCount)
            assertEquals(1, repo.state.value.parcels.size)
            assertEquals(201L, repo.state.value.parcels.first().smsId)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `importFromNotification parses dedups and markStationPickedUp batches pending station`() = runBlocking {
        val tempDir = createTempDirectory("express_notif_test").toFile()
        try {
            val baseTime = 1_765_000_000_000L
            val repo = ExpressRepository(
                smsReader = FakeSmsReader(messages = emptyList()),
                filesDir = tempDir.toOkioPath(),
                dispatchers = testDispatchers(),
            ).apply {
                clockMillis = { baseTime }
            }

            val added1 = repo.importFromNotification(
                title = "菜鸟",
                body = "圆通快递尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件",
                packageName = "com.cainiao.wireless",
                receivedAtMillis = baseTime,
            )
            assertEquals(1, added1)
            assertEquals(ExpressParcelSource.NOTIFICATION, repo.state.value.parcels.first().source)

            // 相同取件码与驿站的重复通知自动去重
            val dup = repo.importFromNotification(
                title = "菜鸟",
                body = "圆通快递尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件",
                packageName = "com.cainiao.wireless",
                receivedAtMillis = baseTime + 5_000L,
            )
            assertEquals(0, dup)

            // 同驿站再入一件包裹，不同驿站入一件包裹
            val added2 = repo.importFromNotification(
                title = "妈妈驿站",
                body = "取货码626377，您的韵达快递已到南信大气象谷驿站",
                packageName = "com.tencent.mm",
                receivedAtMillis = baseTime + 10_000L,
            )
            assertEquals(1, added2)
            repo.addManualParcel("53-5-8238", "南信大东苑文德楼驿站", "中通快递")
            assertEquals(3, repo.state.value.pendingCount)

            val stationName = repo.state.value.pendingParcels.first { it.pickupCode == "213-1-7599" }.station
            val marked = repo.markStationPickedUp(stationName)
            assertEquals(2, marked)
            assertEquals(1, repo.state.value.pendingCount)
            assertEquals("53-5-8238", repo.state.value.pendingParcels.first().pickupCode)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}

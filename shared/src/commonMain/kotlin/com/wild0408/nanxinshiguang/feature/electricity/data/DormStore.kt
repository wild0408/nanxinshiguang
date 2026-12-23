package com.wild0408.nanxinshiguang.feature.electricity.data

import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.security.sha256
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DormReading(
    val campus: ElectricityLocation,
    val building: ElectricityLocation,
    val room: ElectricityLocation,
    val history: List<Pair<Long, Double>> = emptyList(),
) {
    fun record(time: Long, amount: Double): DormReading {
        require(amount.isFinite())
        val samples = if (history.lastOrNull()?.let { time - it.first in 0 until 3600000L } == true)
            history.dropLast(1) else history
        return copy(history = (samples + (time to amount)).takeLast(720))
    }
}

@Serializable
private data class DormEnvelope(val ciphertext: String, val iv: String)

class DormStore(private val runtime: MultiplatformRuntime, private val account: String) {
    private val store by lazy {
        require(account.isNotBlank())
        val id = sha256(account.encodeToByteArray()).toHexString()
        JsonFileStore.fromPath(runtime.filesDir / "dorm_$id.json", DormEnvelope.serializer(), runtime.dispatchers)
    }

    suspend fun read(): DormReading? = withContext(runtime.dispatchers.io) {
        val saved = store.readOrNull() ?: return@withContext null
        val data = runtime.secureVault.decrypt(saved.ciphertext, saved.iv) ?: return@withContext null
        Json.decodeFromString(DormReading.serializer(), data)
    }

    suspend fun save(reading: DormReading) = withContext(runtime.dispatchers.io) {
        val data = runtime.secureVault.encrypt(Json.encodeToString(DormReading.serializer(), reading))
            ?: error("无法保存宿舍配置")
        store.write(DormEnvelope(data.encryptedData, data.iv))
    }
}

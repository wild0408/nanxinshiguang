package com.wild0408.nanxinshiguang.feature.express.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import okio.Path
import kotlin.concurrent.Volatile
import kotlin.math.abs

private const val EXPRESS_TAG = "ExpressRepository"
private const val EXPRESS_STORE_FILE = "express_parcels_v1.json"
private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
private const val CONTENT_DEDUP_WINDOW_MS = 7L * MILLIS_PER_DAY
private const val MAX_DISMISSED_KEYS = 500
private const val MAX_STORED_PARCELS = 300

@Serializable
internal data class ExpressPersistedState(
    val parcels: List<ExpressParcel> = emptyList(),
    val dismissedKeys: List<String> = emptyList(),
    val lastSyncMillis: Long = 0L,
    val scanDays: Int = DEFAULT_EXPRESS_SCAN_DAYS,
)

sealed interface ExpressSyncResult {
    data class Success(val summary: ExpressSyncSummary) : ExpressSyncResult
    data object PermissionDenied : ExpressSyncResult
    data class Failure(val message: String) : ExpressSyncResult
}

data class ExpressImportResult(
    val matchedCount: Int,
    val addedCount: Int,
    val duplicateCount: Int,
)

/**
 * 跨平台快递取件码仓库（Android / Desktop / iOS / 鸿蒙共享，基于 Okio [JsonFileStore] 落盘）。
 */
class ExpressRepository(
    private val smsReader: ExpressSmsReader = NoOpExpressSmsReader,
    filesDir: Path,
    dispatchers: AppDispatchers = DefaultAppDispatchers,
) {
    private val store = JsonFileStore.fromPath(
        path = filesDir / EXPRESS_STORE_FILE,
        serializer = ExpressPersistedState.serializer(),
        dispatchers = dispatchers,
        logTag = EXPRESS_TAG,
    )

    var clockMillis: () -> Long = ::currentTimeMillis

    private val mutex = Mutex()

    @Volatile
    private var loaded = false

    private var persisted = ExpressPersistedState()

    private val _state = MutableStateFlow(ExpressState())
    val state: StateFlow<ExpressState> = _state.asStateFlow()

    fun hasSmsPermission(): Boolean = smsReader.hasReadPermission()

    suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            val raw = store.readOrNull()
            persisted = raw?.copy(
                parcels = raw.parcels.sortedByDescending { it.receivedAtMillis },
                scanDays = raw.scanDays.coerceIn(7, 90),
            ) ?: ExpressPersistedState()
            loaded = true
            publishLocked()
        }
    }

    suspend fun syncFromSms(scanDaysOverride: Int? = null): ExpressSyncResult {
        ensureLoaded()
        val effectiveDays = (scanDaysOverride ?: persisted.scanDays).coerceIn(7, 90)
        val now = clockMillis()
        val sinceMillis = (now - effectiveDays * MILLIS_PER_DAY).coerceAtLeast(0L)

        return when (val readResult = smsReader.readInboxSince(sinceMillis = sinceMillis)) {
            ExpressSmsReadResult.PermissionDenied -> ExpressSyncResult.PermissionDenied
            is ExpressSmsReadResult.Failure -> ExpressSyncResult.Failure(readResult.message)
            is ExpressSmsReadResult.Success -> {
                val parsedItems = mutableListOf<Pair<RawSmsMessage, ParsedExpressSms>>()
                for (sms in readResult.messages) {
                    val parsedList = ExpressSmsParser.parse(sms.body)
                    for (parsed in parsedList) {
                        parsedItems.add(sms to parsed)
                    }
                }

                var newlyAddedCount = 0
                mutex.withLock {
                    val existingParcels = persisted.parcels.toMutableList()
                    val existingByDedupKey = existingParcels.associateBy { it.dedupKey }.toMutableMap()
                    val dismissedSet = persisted.dismissedKeys.toSet()

                    for ((sms, parsed) in parsedItems) {
                        val dedupKey = buildExpressDedupKey(smsId = sms.id, pickupCode = parsed.pickupCode)
                        if (dedupKey in dismissedSet) continue
                        if (dedupKey in existingByDedupKey) continue

                        // 防止用户此前手工粘贴同一条取件码，再同步短信时重复生成
                        val fp = buildExpressContentFingerprint(parsed.pickupCode, parsed.station)
                        val existingSameContentIndex = existingParcels.indexOfFirst { existing ->
                            existing.contentFingerprint == fp &&
                                abs(existing.receivedAtMillis - sms.receivedAtMillis) <= CONTENT_DEDUP_WINDOW_MS
                        }
                        if (existingSameContentIndex >= 0) {
                            val existing = existingParcels[existingSameContentIndex]
                            if (existing.smsId == null) {
                                val upgraded = existing.copy(
                                    smsId = sms.id,
                                    smsSender = sms.sender,
                                    rawSms = existing.rawSms.ifBlank { sms.body },
                                    platform = existing.platform.ifBlank { parsed.platform },
                                    trackingTail = existing.trackingTail.ifBlank { parsed.trackingTail },
                                )
                                existingParcels[existingSameContentIndex] = upgraded
                                existingByDedupKey[upgraded.dedupKey] = upgraded
                            }
                            continue
                        }

                        val newParcel = ExpressParcel(
                            id = dedupKey,
                            pickupCode = parsed.pickupCode,
                            station = parsed.station,
                            carrier = parsed.carrier,
                            platform = parsed.platform,
                            trackingTail = parsed.trackingTail,
                            rawSms = parsed.rawSms,
                            smsId = sms.id,
                            smsSender = sms.sender,
                            receivedAtMillis = sms.receivedAtMillis,
                            isPickedUp = false,
                            source = ExpressParcelSource.SMS,
                        )
                        existingParcels.add(newParcel)
                        existingByDedupKey[dedupKey] = newParcel
                        newlyAddedCount++
                    }

                    persisted = persisted.copy(
                        parcels = existingParcels
                            .sortedByDescending { it.receivedAtMillis }
                            .take(MAX_STORED_PARCELS),
                        lastSyncMillis = now,
                        scanDays = effectiveDays,
                    )
                    saveAndPublishLocked()
                }

                ExpressSyncResult.Success(
                    ExpressSyncSummary(
                        scannedSmsCount = readResult.messages.size,
                        matchedParcelCount = parsedItems.size,
                        newlyAddedCount = newlyAddedCount,
                        syncedAtMillis = now,
                    ),
                )
            }
        }
    }

    suspend fun importFromSmsText(rawText: String): ExpressImportResult {
        ensureLoaded()
        val parsedList = ExpressSmsParser.parseBatch(rawText)
        if (parsedList.isEmpty()) {
            return ExpressImportResult(matchedCount = 0, addedCount = 0, duplicateCount = 0)
        }

        val now = clockMillis()
        var addedCount = 0
        var duplicateCount = 0

        mutex.withLock {
            val existingParcels = persisted.parcels.toMutableList()
            for ((index, parsed) in parsedList.withIndex()) {
                val fp = buildExpressContentFingerprint(parsed.pickupCode, parsed.station)
                val duplicated = existingParcels.any { existing ->
                    existing.contentFingerprint == fp && !existing.isPickedUp
                }
                if (duplicated) {
                    duplicateCount++
                    continue
                }
                val newParcel = ExpressParcel(
                    id = "paste:${randomUuidV4()}",
                    pickupCode = parsed.pickupCode,
                    station = parsed.station,
                    carrier = parsed.carrier,
                    platform = parsed.platform,
                    trackingTail = parsed.trackingTail,
                    rawSms = parsed.rawSms,
                    receivedAtMillis = now + index,
                    isPickedUp = false,
                    source = ExpressParcelSource.CLIPBOARD_PASTE,
                )
                existingParcels.add(newParcel)
                addedCount++
            }

            if (addedCount > 0) {
                persisted = persisted.copy(
                    parcels = existingParcels
                        .sortedByDescending { it.receivedAtMillis }
                        .take(MAX_STORED_PARCELS),
                )
                saveAndPublishLocked()
            }
        }

        return ExpressImportResult(
            matchedCount = parsedList.size,
            addedCount = addedCount,
            duplicateCount = duplicateCount,
        )
    }

    suspend fun addManualParcel(
        pickupCode: String,
        station: String,
        carrier: String,
    ): ExpressParcel? {
        ensureLoaded()
        val cleanCode = pickupCode.trim()
        val cleanStation = station.trim()
        if (cleanCode.isEmpty() || cleanStation.isEmpty()) return null
        val cleanCarrier = carrier.trim().ifBlank { "快递包裹" }
        val now = clockMillis()

        val parcel = ExpressParcel(
            id = "manual:${randomUuidV4()}",
            pickupCode = cleanCode,
            station = cleanStation,
            carrier = cleanCarrier,
            receivedAtMillis = now,
            isPickedUp = false,
            source = ExpressParcelSource.MANUAL,
        )

        mutex.withLock {
            persisted = persisted.copy(
                parcels = (listOf(parcel) + persisted.parcels)
                    .sortedByDescending { it.receivedAtMillis }
                    .take(MAX_STORED_PARCELS),
            )
            saveAndPublishLocked()
        }
        return parcel
    }

    suspend fun updateParcel(
        id: String,
        pickupCode: String,
        station: String,
        carrier: String,
    ) {
        ensureLoaded()
        val cleanCode = pickupCode.trim()
        val cleanStation = station.trim()
        if (cleanCode.isEmpty() || cleanStation.isEmpty()) return
        val cleanCarrier = carrier.trim().ifBlank { "快递包裹" }

        mutex.withLock {
            val updated = persisted.parcels.map { parcel ->
                if (parcel.id == id) {
                    parcel.copy(
                        pickupCode = cleanCode,
                        station = cleanStation,
                        carrier = cleanCarrier,
                    )
                } else {
                    parcel
                }
            }
            persisted = persisted.copy(parcels = updated)
            saveAndPublishLocked()
        }
    }

    suspend fun importFromNotification(
        title: String,
        body: String,
        packageName: String,
        receivedAtMillis: Long = clockMillis(),
    ): Int {
        val combined = buildString {
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            if (cleanTitle.isNotEmpty() && !cleanBody.contains(cleanTitle)) {
                append("【").append(cleanTitle).append("】")
            }
            append(cleanBody)
        }.trim()
        if (combined.isEmpty()) return 0

        val parsedList = ExpressSmsParser.parse(combined)
        if (parsedList.isEmpty()) return 0

        ensureLoaded()
        var addedCount = 0
        mutex.withLock {
            val existingParcels = persisted.parcels.toMutableList()
            for ((index, parsed) in parsedList.withIndex()) {
                val fp = buildExpressContentFingerprint(parsed.pickupCode, parsed.station)
                val duplicated = existingParcels.any { existing ->
                    existing.contentFingerprint == fp &&
                        abs(existing.receivedAtMillis - receivedAtMillis) <= CONTENT_DEDUP_WINDOW_MS
                }
                if (duplicated) continue
                val newParcel = ExpressParcel(
                    id = "notif:${randomUuidV4()}",
                    pickupCode = parsed.pickupCode,
                    station = parsed.station,
                    carrier = parsed.carrier,
                    platform = parsed.platform.ifBlank { title.trim() },
                    trackingTail = parsed.trackingTail,
                    rawSms = parsed.rawSms,
                    smsSender = packageName,
                    receivedAtMillis = receivedAtMillis + index,
                    isPickedUp = false,
                    source = ExpressParcelSource.NOTIFICATION,
                )
                existingParcels.add(newParcel)
                addedCount++
            }
            if (addedCount > 0) {
                persisted = persisted.copy(
                    parcels = existingParcels
                        .sortedByDescending { it.receivedAtMillis }
                        .take(MAX_STORED_PARCELS),
                )
                saveAndPublishLocked()
            }
        }
        return addedCount
    }

    suspend fun markParcelPickedUp(id: String): Boolean {
        ensureLoaded()
        val now = clockMillis()
        var changed = false
        mutex.withLock {
            val updated = persisted.parcels.map { parcel ->
                if (parcel.id == id && !parcel.isPickedUp) {
                    changed = true
                    parcel.copy(isPickedUp = true, pickedUpAtMillis = now)
                } else {
                    parcel
                }
            }
            if (changed) {
                persisted = persisted.copy(parcels = updated)
                saveAndPublishLocked()
            }
        }
        return changed
    }

    suspend fun markStationPickedUp(station: String): Int {
        ensureLoaded()
        val targetStation = station.trim()
        if (targetStation.isEmpty()) return 0
        val now = clockMillis()
        var count = 0
        mutex.withLock {
            val updated = persisted.parcels.map { parcel ->
                if (!parcel.isPickedUp && parcel.station == targetStation) {
                    count++
                    parcel.copy(isPickedUp = true, pickedUpAtMillis = now)
                } else {
                    parcel
                }
            }
            if (count > 0) {
                persisted = persisted.copy(parcels = updated)
                saveAndPublishLocked()
            }
        }
        return count
    }

    suspend fun togglePickedUp(id: String) {
        ensureLoaded()
        val now = clockMillis()
        mutex.withLock {
            val updated = persisted.parcels.map { parcel ->
                if (parcel.id == id) {
                    val nextPicked = !parcel.isPickedUp
                    parcel.copy(
                        isPickedUp = nextPicked,
                        pickedUpAtMillis = if (nextPicked) now else null,
                    )
                } else {
                    parcel
                }
            }
            persisted = persisted.copy(parcels = updated)
            saveAndPublishLocked()
        }
    }

    suspend fun deleteParcel(id: String) {
        ensureLoaded()
        mutex.withLock {
            val target = persisted.parcels.firstOrNull { it.id == id } ?: return
            val nextDismissed = if (target.smsId != null) {
                (persisted.dismissedKeys + target.dedupKey).distinct().takeLast(MAX_DISMISSED_KEYS)
            } else {
                persisted.dismissedKeys
            }
            persisted = persisted.copy(
                parcels = persisted.parcels.filterNot { it.id == id },
                dismissedKeys = nextDismissed,
            )
            saveAndPublishLocked()
        }
    }

    suspend fun clearPickedUp() {
        ensureLoaded()
        mutex.withLock {
            val pickedUpSmsKeys = persisted.parcels
                .filter { it.isPickedUp && it.smsId != null }
                .map { it.dedupKey }
            val nextDismissed = (persisted.dismissedKeys + pickedUpSmsKeys)
                .distinct()
                .takeLast(MAX_DISMISSED_KEYS)
            persisted = persisted.copy(
                parcels = persisted.parcels.filter { !it.isPickedUp },
                dismissedKeys = nextDismissed,
            )
            saveAndPublishLocked()
        }
    }

    suspend fun updateScanDays(days: Int) {
        ensureLoaded()
        val clamped = days.coerceIn(7, 90)
        mutex.withLock {
            if (persisted.scanDays == clamped) return
            persisted = persisted.copy(scanDays = clamped)
            saveAndPublishLocked()
        }
    }

    private suspend fun saveAndPublishLocked() {
        store.write(persisted)
        publishLocked()
    }

    private fun publishLocked() {
        _state.value = ExpressState(
            parcels = persisted.parcels,
            lastSyncMillis = persisted.lastSyncMillis,
            scanDays = persisted.scanDays,
            isLoaded = true,
        )
    }
}

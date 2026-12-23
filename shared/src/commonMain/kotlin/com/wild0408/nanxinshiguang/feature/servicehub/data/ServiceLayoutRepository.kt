package com.wild0408.nanxinshiguang.feature.servicehub.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.Path
import kotlin.concurrent.Volatile

private const val LAYOUT_TAG = "ServiceLayoutRepository"
private const val LAYOUT_STORE_FILE = "service_hub_bento_layout_v1.json"

/**
 * 跨平台服务页 Bento 布局仓库（Android / Desktop / iOS / 鸿蒙共享，基于 Okio [JsonFileStore] 落盘）。
 */
class ServiceLayoutRepository(
    filesDir: Path,
    dispatchers: AppDispatchers = DefaultAppDispatchers,
) {
    private val store = JsonFileStore.fromPath(
        path = filesDir / LAYOUT_STORE_FILE,
        serializer = ServiceLayoutConfig.serializer(),
        dispatchers = dispatchers,
        logTag = LAYOUT_TAG,
    )

    private val mutex = Mutex()

    @Volatile
    private var loaded = false

    private var currentConfig: ServiceLayoutConfig = ServiceLayoutConfig.defaultConfig()

    private val _items = MutableStateFlow(currentConfig.items)
    val items: StateFlow<List<ServiceLayoutItem>> = _items.asStateFlow()

    suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            val persisted = store.readOrNull()
            val sanitized = ServiceLayoutEngine.sanitizeConfig(persisted)
            currentConfig = sanitized
            _items.value = sanitized.items
            loaded = true
            if (persisted != null && persisted != sanitized) {
                store.write(sanitized)
            }
        }
    }

    suspend fun saveOrder(newItems: List<ServiceLayoutItem>) {
        ensureLoaded()
        mutex.withLock {
            val next = ServiceLayoutEngine.sanitizeConfig(
                currentConfig.copy(items = newItems),
            )
            if (next.items == currentConfig.items) return
            currentConfig = next
            _items.value = next.items
            store.write(next)
        }
    }

    suspend fun resizeItem(id: String, newSpan: ServiceCardSpan) {
        ensureLoaded()
        mutex.withLock {
            var changed = false
            val updated = currentConfig.items.map { item ->
                if (item.id == id) {
                    val normalized = item.type.normalizeSpan(newSpan)
                    if (normalized != item.span) {
                        changed = true
                        item.copy(span = normalized)
                    } else {
                        item
                    }
                } else {
                    item
                }
            }
            if (!changed) return
            currentConfig = currentConfig.copy(items = updated)
            _items.value = updated
            store.write(currentConfig)
        }
    }

    suspend fun removeItem(id: String): ServiceLayoutItem? {
        ensureLoaded()
        var removed: ServiceLayoutItem? = null
        mutex.withLock {
            val idx = currentConfig.items.indexOfFirst { it.id == id }
            if (idx < 0) return null
            removed = currentConfig.items[idx]
            val updated = currentConfig.items.toMutableList().apply { removeAt(idx) }
            currentConfig = currentConfig.copy(items = updated)
            _items.value = updated
            store.write(currentConfig)
        }
        return removed
    }

    suspend fun addFunctionalCard(
        type: ServiceCardType,
        span: ServiceCardSpan = type.defaultSpan,
    ): ServiceLayoutItem? {
        if (type.isSectionHeader) return null
        ensureLoaded()
        var created: ServiceLayoutItem? = null
        mutex.withLock {
            if (currentConfig.items.any { it.type == type }) return null
            val item = ServiceLayoutItem(
                id = type.name,
                type = type,
                span = type.normalizeSpan(span),
            )
            created = item
            val updated = currentConfig.items + item
            currentConfig = currentConfig.copy(items = updated)
            _items.value = updated
            store.write(currentConfig)
        }
        return created
    }

    suspend fun addSectionHeader(
        presetKey: String? = null,
        customTitle: String? = null,
    ): ServiceLayoutItem {
        ensureLoaded()
        lateinit var created: ServiceLayoutItem
        mutex.withLock {
            val id = if (presetKey != null && currentConfig.items.none { it.id == "section_$presetKey" }) {
                "section_$presetKey"
            } else {
                "section_${randomUuidV4().take(8)}"
            }
            created = ServiceLayoutItem(
                id = id,
                type = ServiceCardType.SECTION_HEADER,
                span = ServiceCardSpan.FOUR_BY_ONE,
                sectionPresetKey = presetKey,
                customTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() },
            )
            val updated = currentConfig.items + created
            currentConfig = currentConfig.copy(items = updated)
            _items.value = updated
            store.write(currentConfig)
        }
        return created
    }

    suspend fun renameSectionHeader(id: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return
        ensureLoaded()
        mutex.withLock {
            var changed = false
            val updated = currentConfig.items.map { item ->
                if (item.id == id && item.type.isSectionHeader) {
                    changed = true
                    item.copy(customTitle = trimmed)
                } else {
                    item
                }
            }
            if (!changed) return
            currentConfig = currentConfig.copy(items = updated)
            _items.value = updated
            store.write(currentConfig)
        }
    }

    suspend fun applyPreset(preset: ServiceLayoutPreset) {
        ensureLoaded()
        mutex.withLock {
            val next = ServiceLayoutConfig(
                schemaVersion = ServiceLayoutConfig.CURRENT_SCHEMA_VERSION,
                items = ServiceLayoutConfig.presetItems(preset),
                knownFunctionalTypes = ServiceCardType.functionalTypes,
            )
            currentConfig = next
            _items.value = next.items
            store.write(next)
        }
    }

    suspend fun importShareCode(rawCode: String): Boolean {
        val decoded = ServiceLayoutCodec.decode(rawCode) ?: return false
        ensureLoaded()
        mutex.withLock {
            val next = ServiceLayoutConfig(
                schemaVersion = ServiceLayoutConfig.CURRENT_SCHEMA_VERSION,
                items = decoded,
                knownFunctionalTypes = ServiceCardType.functionalTypes,
            )
            currentConfig = next
            _items.value = next.items
            store.write(next)
        }
        return true
    }

    fun exportShareCode(): String = ServiceLayoutCodec.encode(_items.value)

    suspend fun resetToDefault() {
        applyPreset(ServiceLayoutPreset.BALANCED)
    }
}

package com.wild0408.nanxinshiguang.feature.settings.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupCompletenessTest {
    @Test
    fun requiresEveryDeclaredModuleExactlyOnce() {
        val modules = listOf(ModuleInfo("course", 1), ModuleInfo("style", 1))
        val meta = BackupMeta(1L, 1, "1", modules)
        val data = mapOf("course" to byteArrayOf(1), "style" to byteArrayOf(2))
        assertTrue(AppBackupPackage(meta, data).isComplete())
        assertFalse(AppBackupPackage(meta, data - "course").isComplete())
        assertFalse(AppBackupPackage(meta, data + ("style" to byteArrayOf())).isComplete())
        assertFalse(AppBackupPackage(meta.copy(modules = modules + modules), data).isComplete())
        assertFalse(AppBackupPackage(meta.copy(modules = emptyList()), data).isComplete())
    }
}

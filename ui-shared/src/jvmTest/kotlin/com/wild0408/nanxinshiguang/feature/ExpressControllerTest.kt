package com.wild0408.nanxinshiguang.feature

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressController
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressFilterTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpressControllerTest {

    @Test
    fun expressControllerManagesManualParcelsTabsStationsAndClearPickedUp() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val tempDir = Files.createTempDirectory("express-ctrl-test").toFile()
        try {
            val unconfined = object : AppDispatchers {
                override val io = Dispatchers.Unconfined
                override val default = Dispatchers.Unconfined
                override val main = Dispatchers.Unconfined
            }
            val repository = ExpressRepository(
                filesDir = tempDir.absolutePath.toPath(),
                dispatchers = unconfined,
            )
            repository.ensureLoaded()

            val controller = ExpressController(scope = scope, repository = repository)

            // Invalid manual parcel emits feedback and returns false
            var addedOk = true
            controller.addManualParcel("", "", "") { addedOk = it }
            assertFalse(addedOk)
            assertNotNull(controller.sharedUiState.value.feedbackMessage)
            controller.consumeFeedback()
            assertNull(controller.sharedUiState.value.feedbackMessage)

            // Valid manual parcel adds to pending, switches tab back to PENDING
            controller.selectTab(ExpressFilterTab.PICKED_UP)
            controller.addManualParcel("12-3-4567", "菜鸟驿站中苑", "中通") { addedOk = it }
            assertTrue(addedOk)
            assertEquals(ExpressFilterTab.PENDING, controller.sharedUiState.value.selectedTab)
            assertEquals(1, controller.expressState.value.pendingParcels.size)

            // Select station then mark station picked up clears selectedStation
            controller.selectStation("菜鸟驿站中苑")
            assertEquals("菜鸟驿站中苑", controller.sharedUiState.value.selectedStation)
            controller.markStationPickedUp("菜鸟驿站中苑")
            assertNull(controller.sharedUiState.value.selectedStation)
            assertEquals(0, controller.expressState.value.pendingParcels.size)
            assertEquals(1, controller.expressState.value.pickedUpParcels.size)

            // Clear picked up removes picked up parcels
            controller.clearPickedUp()
            assertEquals(0, controller.expressState.value.pickedUpParcels.size)
        } finally {
            scope.cancel()
            tempDir.deleteRecursively()
        }
    }
}

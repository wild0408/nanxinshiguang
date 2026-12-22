package com.wild0408.nanxinshiguang.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalAccountScreen
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalBindScreen
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalQrScanScreen
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailScreen
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinScreen
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapScreen
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingScreen
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardScreen
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapScreen
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityCenterScreen
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressScreen
import com.wild0408.nanxinshiguang.feature.exam.ui.ExamScheduleScreen
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomScreen
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeCenterScreen
import com.wild0408.nanxinshiguang.feature.grade.ui.InnovationCreditScreen
import com.wild0408.nanxinshiguang.feature.grade.ui.LaborScoreDetailsScreen
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryScreen
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.PocketUniScreen
import com.wild0408.nanxinshiguang.feature.sevenma.ui.SevenMaScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.ComboScheduleEditScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceListScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameListScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableConversionScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.ManageCourseTablesScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.NotificationSettingsScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.OpenSourceLicensesScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickActionsScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeleteScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SingleScheduleEditScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SystemDiagnosticsScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.TimeScheduleManagementScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.TweakScheduleScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.WidgetGalleryScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsViewModel

@Composable
internal fun SecondaryScreenHost(
    destination: Destination,
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    settingsViewModel: SettingsViewModel,
) {
    when (destination) {
        Destination.TimeScheduleManagement -> TimeScheduleManagementScreen(
            onBack = onBack,
            onEditSingleSchedule = { tableId, isPublic, copyFromId ->
                onNavigate(Destination.SingleScheduleEdit(tableId, isPublic, copyFromId))
            },
            onEditComboSchedule = { comboId, copyFromId ->
                onNavigate(Destination.ComboScheduleEdit(comboId, copyFromId))
            },
        )
        Destination.GradeCenter -> GradeCenterScreen(onNavigate, onBack)
        Destination.GradeDetails -> GradeCenterScreen(onNavigate, onBack, details = true)
        Destination.LaborScoreDetails -> LaborScoreDetailsScreen(
            onBack = onBack,
            onBind = { onNavigate(Destination.PortalBind) },
        )
        Destination.InnovationCreditDetails -> InnovationCreditScreen(onNavigate = onNavigate, onBack = onBack)
        Destination.ExamSchedule -> ExamScheduleScreen(onNavigate = onNavigate, onBack = onBack)
        Destination.FreeClassroom -> FreeClassroomScreen(onNavigate = onNavigate, onBack = onBack)
        Destination.Library -> LibraryScreen(onNavigate = onNavigate, onBack = onBack)
        is Destination.Bulletin -> BulletinScreen(
            onNavigate = onNavigate,
            onBack = onBack,
            initialSubscribedTab = destination.initialSubscribedTab,
        )
        is Destination.BulletinDetail -> BulletinDetailScreen(
            item = BulletinItem(
                id = destination.id,
                title = destination.title,
                url = destination.url,
                categoryLabel = destination.categoryLabel,
                publisher = destination.publisher,
                publishDate = destination.publishDate,
            ),
            onBack = onBack,
        )
        Destination.ElectricityCenter -> ElectricityCenterScreen(onBack)
        Destination.CampusCard -> CampusCardScreen(onNavigate = onNavigate, onBack = onBack)
        Destination.BusMap -> BusMapScreen(onBack)
        is Destination.CampusMap -> CampusMapScreen(
            onNavigate = onNavigate,
            onBack = onBack,
            initialQuery = destination.initialQuery,
        )
        Destination.CampusBooking -> CampusBookingScreen(onNavigate = onNavigate, onBack = onBack)
        Destination.PocketUni -> PocketUniScreen(onBack = onBack)
        is Destination.SevenMa -> SevenMaScreen(
            onBack = onBack,
            autoOpenScan = destination.autoOpenScan,
        )
        Destination.ExpressDelivery -> ExpressScreen(onNavigate = onNavigate, onBack = onBack)
        Destination.PortalAccount -> PortalAccountScreen(onNavigate, onBack)
        Destination.PortalBind -> PortalBindScreen(onBack = onBack, onCompleted = onBack)
        Destination.PortalQrScan -> PortalQrScanScreen(onBack = onBack)
        Destination.QuickActions -> QuickActionsScreen(onNavigate, onBack)
        Destination.TweakSchedule -> TweakScheduleScreen(onBack)
        Destination.QuickDelete -> QuickDeleteScreen(onBack)
        Destination.NotificationSettings -> NotificationSettingsScreen(
            onNavigate = onNavigate,
            onBack = onBack,
        )
        Destination.WidgetGallery -> WidgetGalleryScreen(onBack = onBack)
        Destination.SystemDiagnostics -> SystemDiagnosticsScreen(
            onNavigate = onNavigate,
            onBack = onBack,
        )
        Destination.CourseTableConversion -> CourseTableConversionScreen(onNavigate, onBack)
        Destination.ThemeSettings -> ThemeSettingsScreen(onBack, settingsViewModel)
        Destination.MoreOptions -> MoreOptionsScreen(onNavigate, onBack, settingsViewModel)
        Destination.OpenSourceLicenses -> OpenSourceLicensesScreen(onBack)
        Destination.BackupAndRestore -> BackupScreen(onBack)
        Destination.ManageCourseTables -> ManageCourseTablesScreen(onBack)
        Destination.StyleSettings -> StyleSettingsScreen(onBack)
        Destination.CourseManagementList -> CourseNameListScreen(onNavigate, onBack)
        is Destination.CourseManagementDetail -> CourseInstanceListScreen(
            courseName = destination.courseName,
            onBack = onBack,
            onNavigate = onNavigate,
        )
        is Destination.AddEditCourse -> AddEditCourseScreen(onBack, destination.courseId)
        is Destination.SingleScheduleEdit -> SingleScheduleEditScreen(
            tableId = destination.tableId,
            isPublic = destination.isPublic,
            copyFromId = destination.copyFromId,
            onBack = onBack,
        )
        is Destination.ComboScheduleEdit -> ComboScheduleEditScreen(
            comboId = destination.comboId,
            copyFromId = destination.copyFromId,
            onBack = onBack,
        )
        is Destination.MainDestination -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                NexioText(
                    text = stringResource(R.string.label_unsupported_destination),
                    style = NexioTheme.textStyles.body1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

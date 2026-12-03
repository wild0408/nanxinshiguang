package com.wild0408.nanxinshiguang.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.bulletin.BulletinItem
import com.wild0408.nanxinshiguang.ui.portal.PortalAccountScreen
import com.wild0408.nanxinshiguang.ui.portal.PortalBindScreen
import com.wild0408.nanxinshiguang.ui.portal.PortalQrScanScreen
import com.wild0408.nanxinshiguang.ui.service.BulletinDetailScreen
import com.wild0408.nanxinshiguang.ui.service.BulletinScreen
import com.wild0408.nanxinshiguang.ui.service.BusMapScreen
import com.wild0408.nanxinshiguang.ui.service.CampusBookingScreen
import com.wild0408.nanxinshiguang.ui.service.CampusCardScreen
import com.wild0408.nanxinshiguang.ui.service.CampusMapScreen
import com.wild0408.nanxinshiguang.ui.service.ElectricityCenterScreen
import com.wild0408.nanxinshiguang.ui.service.ExamScheduleScreen
import com.wild0408.nanxinshiguang.ui.service.FreeClassroomScreen
import com.wild0408.nanxinshiguang.ui.service.GradeCenterScreen
import com.wild0408.nanxinshiguang.ui.service.InnovationCreditScreen
import com.wild0408.nanxinshiguang.ui.service.LaborScoreDetailsScreen
import com.wild0408.nanxinshiguang.ui.service.LibraryScreen
import com.wild0408.nanxinshiguang.ui.service.PocketUniScreen
import com.wild0408.nanxinshiguang.ui.settings.AddEditCourseScreen
import com.wild0408.nanxinshiguang.ui.settings.BackupScreen
import com.wild0408.nanxinshiguang.ui.settings.ComboScheduleEditScreen
import com.wild0408.nanxinshiguang.ui.settings.CourseInstanceListScreen
import com.wild0408.nanxinshiguang.ui.settings.CourseNameListScreen
import com.wild0408.nanxinshiguang.ui.settings.CourseTableConversionScreen
import com.wild0408.nanxinshiguang.ui.settings.LanguageSettingsScreen
import com.wild0408.nanxinshiguang.ui.settings.ManageCourseTablesScreen
import com.wild0408.nanxinshiguang.ui.settings.MoreOptionsScreen
import com.wild0408.nanxinshiguang.ui.settings.NotificationSettingsScreen
import com.wild0408.nanxinshiguang.ui.settings.OpenSourceLicensesScreen
import com.wild0408.nanxinshiguang.ui.settings.QuickActionsScreen
import com.wild0408.nanxinshiguang.ui.settings.QuickDeleteScreen
import com.wild0408.nanxinshiguang.ui.settings.SingleScheduleEditScreen
import com.wild0408.nanxinshiguang.ui.settings.StyleSettingsScreen
import com.wild0408.nanxinshiguang.ui.settings.SystemDiagnosticsScreen
import com.wild0408.nanxinshiguang.ui.settings.ThemeSettingsScreen
import com.wild0408.nanxinshiguang.ui.settings.TimeScheduleManagementScreen
import com.wild0408.nanxinshiguang.ui.settings.TweakScheduleScreen
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.main.SettingsViewModel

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
        Destination.CampusMap -> CampusMapScreen(onNavigate = onNavigate, onBack = onBack)
        Destination.CampusBooking -> CampusBookingScreen(onNavigate = onNavigate, onBack = onBack)
        Destination.PocketUni -> PocketUniScreen(onBack = onBack)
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
        Destination.SystemDiagnostics -> SystemDiagnosticsScreen(
            onNavigate = onNavigate,
            onBack = onBack,
        )
        Destination.CourseTableConversion -> CourseTableConversionScreen(onNavigate, onBack)
        Destination.LanguageSettings -> LanguageSettingsScreen(onBack)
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

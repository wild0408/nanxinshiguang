package com.wild0408.nanxinshiguang.feature.classroom.ui

import com.wild0408.nanxinshiguang.core.ui.viewmodel.SharedFreeClassroomViewModel
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.FreeClassroomDayData
import com.wild0408.nanxinshiguang.feature.portal.data.FreeClassroomBuildingsResult
import com.wild0408.nanxinshiguang.feature.portal.data.FreeClassroomQueryResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class FreeClassroomViewModel(
    session: PortalSession,
    credentials: PortalCredentialRepository,
) : SharedFreeClassroomViewModel(
    dataSource = object : FreeClassroomDataSource {
        override suspend fun isLoggedIn(): Boolean {
            credentials.load()
            return credentials.state.value is PortalBindingState.Bound
        }

        override suspend fun fetchBuildings(): FreeClassroomLoadOutcome<List<CampusBuilding>> =
            when (val res = session.fetchFreeClassroomBuildings()) {
                is FreeClassroomBuildingsResult.Success -> FreeClassroomLoadOutcome.Success(res.buildings)
                is FreeClassroomBuildingsResult.NotLoggedIn -> FreeClassroomLoadOutcome.NotLoggedIn(res.message)
                is FreeClassroomBuildingsResult.NetworkError -> FreeClassroomLoadOutcome.NetworkError(res.message)
                is FreeClassroomBuildingsResult.Error -> FreeClassroomLoadOutcome.Error(res.message)
            }

        override suspend fun fetchClassrooms(
            dateKey: String,
            building: CampusBuilding,
        ): FreeClassroomLoadOutcome<FreeClassroomDayData> =
            when (val res = session.fetchFreeClassrooms(dateKey, building)) {
                is FreeClassroomQueryResult.Success -> FreeClassroomLoadOutcome.Success(res.data)
                is FreeClassroomQueryResult.NotLoggedIn -> FreeClassroomLoadOutcome.NotLoggedIn(res.message)
                is FreeClassroomQueryResult.NetworkError -> FreeClassroomLoadOutcome.NetworkError(res.message)
                is FreeClassroomQueryResult.Error -> FreeClassroomLoadOutcome.Error(res.message)
            }
    },
)

package com.wild0408.nanxinshiguang.ui.service

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.repository.PortalBindingState
import com.wild0408.nanxinshiguang.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.portal.PortalAccountViewModel
import org.koin.compose.viewmodel.koinViewModel

private val BoundGreen = Color(0xFF2E9E5B)

private data class ServiceTileItem(
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val destination: Destination,
)

@Composable
fun ServiceScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    portalViewModel: PortalAccountViewModel = koinViewModel(),
) {
    val portalState by portalViewModel.state.collectAsStateWithLifecycle()
    val profile by portalViewModel.profile.collectAsStateWithLifecycle()
    val primary = NexioTheme.colorScheme.primary

    val serviceTiles = listOf(
        ServiceTileItem(
            title = stringResource(R.string.title_grade_center),
            subtitle = stringResource(R.string.service_grade_summary),
            iconRes = R.drawable.list_alt_24px,
            destination = Destination.GradeCenter,
        ),
        ServiceTileItem(
            title = "考试安排",
            subtitle = "排考时间地点与考前倒计时",
            iconRes = R.drawable.calendar_today_24px,
            destination = Destination.ExamSchedule,
        ),
        ServiceTileItem(
            title = "空教室查询",
            subtitle = "按教学楼与节次查实时空闲教室",
            iconRes = R.drawable.class_24px,
            destination = Destination.FreeClassroom,
        ),
        ServiceTileItem(
            title = "图书馆",
            subtitle = "馆藏图书检索与当前借阅",
            iconRes = R.drawable.local_library_24px,
            destination = Destination.Library,
        ),
        ServiceTileItem(
            title = stringResource(R.string.title_electricity_center),
            subtitle = stringResource(R.string.service_electricity_summary),
            iconRes = R.drawable.electricity_24px,
            destination = Destination.ElectricityCenter,
        ),
        ServiceTileItem(
            title = stringResource(R.string.title_bus_map),
            subtitle = stringResource(R.string.service_bus_summary),
            iconRes = R.drawable.directions_bus_24px,
            destination = Destination.BusMap,
        ),
    )

    MainTabScaffold(
        title = stringResource(R.string.nav_service),
        contentBackdrop = contentBackdrop,
    ) { contentPadding, scrollBehavior, _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. 统一门户身份状态卡（紧凑身份条 + 实时绑定状态点）
            item(key = "portal_passport_strip") {
                val bound = portalState as? PortalBindingState.Bound
                val displayName = when {
                    bound != null -> profile?.name?.ifBlank { bound.bundle.studentId } ?: bound.bundle.studentId.orEmpty()
                    portalState == PortalBindingState.Loading -> stringResource(R.string.status_loading)
                    else -> stringResource(R.string.title_portal_account)
                }
                val displaySub = when {
                    bound != null -> listOfNotNull(
                        bound.bundle.studentId?.takeIf { it.isNotBlank() }?.let { "学号 $it" },
                        profile?.departmentName?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifBlank { "统一身份认证已绑定" }
                    portalState == PortalBindingState.Loading -> "正在读取认证状态..."
                    else -> "未绑定，点击登录南信大统一门户"
                }
                val avatarText = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSpringClickable(pressedScale = 0.975f) {
                            onNavigate(Destination.PortalAccount)
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = avatarText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = primary,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                NexioText(
                                    text = displayName,
                                    style = NexioTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (bound != null) BoundGreen
                                            else NexioTheme.colorScheme.outline.copy(alpha = 0.5f),
                                        ),
                                )
                            }
                            NexioText(
                                text = displaySub,
                                fontSize = 12.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = NexioIcons.ChevronForward,
                            contentDescription = null,
                            tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // 2. 校园服务可视化磁贴（2 列清爽图标网格 + 弹性按压反馈）
            item(key = "campus_services_grid") {
                SmallTitle(text = "校园服务")
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    serviceTiles.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowItems.forEach { item ->
                                ServiceGridCard(
                                    item = item,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onNavigate(item.destination) },
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServiceGridCard(
    item: ServiceTileItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val iconShape = remember { ContinuousRoundedRectangle(12.dp) }
    Card(
        modifier = modifier.pressSpringClickable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(iconShape)
                    .background(primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(item.iconRes),
                    contentDescription = item.title,
                    tint = primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                NexioText(
                    text = item.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = item.subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

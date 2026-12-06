package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.numberpicker.NumberPicker
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/**
 * NexioUI 原生三列滚轮日期选择弹窗（OverlayDialog + NumberPicker）。
 * 自动按大小月与闰年修正当月天数，带惯性滚动与跨格触感反馈。
 */
@Composable
fun NexioDatePickerDialog(
    show: Boolean,
    title: String,
    initialDate: LocalDate,
    yearRange: IntRange = (initialDate.year - 5)..(initialDate.year + 5),
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    var year by remember { mutableIntStateOf(initialDate.year.coerceIn(yearRange)) }
    var month by remember { mutableIntStateOf(initialDate.month.number) }
    var day by remember { mutableIntStateOf(initialDate.day) }

    LaunchedEffect(show, initialDate) {
        if (show) {
            year = initialDate.year.coerceIn(yearRange)
            month = initialDate.month.number
            day = initialDate.day
        }
    }

    val maxDay = daysInMonth(year, month)
    LaunchedEffect(maxDay) {
        if (day > maxDay) day = maxDay
    }

    OverlayDialog(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                // 居中选中行高亮底条
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NexioTheme.colorScheme.surfaceContainer),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NumberPicker(
                        value = year,
                        onValueChange = { year = it },
                        range = yearRange,
                        label = { "${it}年" },
                        visibleItemCount = 5,
                        itemHeight = 40.dp,
                        textStyle = NexioTheme.textStyles.title4,
                        modifier = Modifier.weight(1.25f),
                    )
                    NumberPicker(
                        value = month,
                        onValueChange = { month = it },
                        range = 1..12,
                        label = { "${it}月" },
                        visibleItemCount = 5,
                        wrapAround = true,
                        itemHeight = 40.dp,
                        textStyle = NexioTheme.textStyles.title4,
                        modifier = Modifier.weight(1f),
                    )
                    NumberPicker(
                        value = day.coerceIn(1, maxDay),
                        onValueChange = { day = it },
                        range = 1..maxDay,
                        label = { "${it}日" },
                        visibleItemCount = 5,
                        wrapAround = true,
                        itemHeight = 40.dp,
                        textStyle = NexioTheme.textStyles.title4,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NexioTextButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = stringResource(R.string.action_confirm),
                    primary = true,
                    onClick = {
                        val safeDay = day.coerceIn(1, daysInMonth(year, month))
                        onConfirm(LocalDate(year, month, safeDay))
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * NexioUI 原生起止时间滚轮选择弹窗（OverlayDialog + 分段切换 + 时/分双滚轮 + 快捷课长）。
 */
@Composable
fun NexioTimeRangePickerDialog(
    show: Boolean,
    title: String,
    initialStart: String,
    initialEnd: String,
    onConfirm: (start: String, end: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var editingEnd by remember { mutableStateOf(false) }
    var startHour by remember { mutableIntStateOf(8) }
    var startMinute by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(8) }
    var endMinute by remember { mutableIntStateOf(45) }

    LaunchedEffect(show, initialStart, initialEnd) {
        if (show) {
            editingEnd = false
            val (sh, sm) = parseHourMinute(initialStart, 8, 0)
            val (eh, em) = parseHourMinute(initialEnd, 8, 45)
            startHour = sh
            startMinute = sm
            endHour = eh
            endMinute = em
        }
    }

    val activeHour = if (editingEnd) endHour else startHour
    val activeMinute = if (editingEnd) endMinute else startMinute
    val startFormatted = formatHourMinute(startHour, startMinute)
    val endFormatted = formatHourMinute(endHour, endMinute)

    OverlayDialog(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部 开始 / 结束 分段切换条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(NexioTheme.colorScheme.surfaceContainer)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TimeSegmentTab(
                    label = "开始",
                    valueText = startFormatted,
                    selected = !editingEnd,
                    onClick = { editingEnd = false },
                    modifier = Modifier.weight(1f),
                )
                TimeSegmentTab(
                    label = "结束",
                    valueText = endFormatted,
                    selected = editingEnd,
                    onClick = { editingEnd = true },
                    modifier = Modifier.weight(1f),
                )
            }

            // 时 / 分 双列滚轮
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NexioTheme.colorScheme.surfaceContainer),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NumberPicker(
                        value = activeHour,
                        onValueChange = { h ->
                            if (editingEnd) endHour = h else startHour = h
                        },
                        range = 0..23,
                        label = { it.toString().padStart(2, '0') },
                        visibleItemCount = 5,
                        wrapAround = true,
                        itemHeight = 42.dp,
                        textStyle = NexioTheme.textStyles.title3,
                        modifier = Modifier.weight(1f),
                    )
                    NexioText(
                        text = ":",
                        style = NexioTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NumberPicker(
                        value = activeMinute,
                        onValueChange = { m ->
                            if (editingEnd) endMinute = m else startMinute = m
                        },
                        range = 0..59,
                        label = { it.toString().padStart(2, '0') },
                        visibleItemCount = 5,
                        wrapAround = true,
                        itemHeight = 42.dp,
                        textStyle = NexioTheme.textStyles.title3,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 快捷课长胶囊（基于当前开始时间一键计算结束时间）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                listOf(45, 50, 90).forEach { mins ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(NexioTheme.colorScheme.surfaceContainer)
                            .pressSpringClickable(
                                pressedScale = 0.94f,
                                hapticOnClick = true,
                                onClick = {
                                    val total = (startHour * 60 + startMinute + mins).coerceAtMost(23 * 60 + 59)
                                    endHour = total / 60
                                    endMinute = total % 60
                                },
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        NexioText(
                            text = "+${mins} 分钟",
                            style = NexioTheme.textStyles.footnote1,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NexioTextButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = stringResource(R.string.action_confirm),
                    primary = true,
                    onClick = {
                        if (startHour * 60 + startMinute >= endHour * 60 + endMinute) {
                            ToastManager.show("结束时间需晚于开始时间")
                            return@NexioTextButton
                        }
                        onConfirm(startFormatted, endFormatted)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * NexioUI 原生单列数值滚轮选择弹窗（OverlayDialog + NumberPicker）。
 */
@Composable
fun NexioNumberPickerDialog(
    show: Boolean,
    title: String,
    initialValue: Int,
    range: IntRange,
    label: (Int) -> String = { it.toString() },
    wrapAround: Boolean = false,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var current by remember { mutableIntStateOf(initialValue.coerceIn(range)) }
    LaunchedEffect(show, initialValue) {
        if (show) current = initialValue.coerceIn(range)
    }

    OverlayDialog(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NexioTheme.colorScheme.surfaceContainer),
                )
                NumberPicker(
                    value = current,
                    onValueChange = { current = it },
                    range = range,
                    label = label,
                    visibleItemCount = 5,
                    wrapAround = wrapAround,
                    itemHeight = 42.dp,
                    textStyle = NexioTheme.textStyles.title3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NexioTextButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = stringResource(R.string.action_confirm),
                    primary = true,
                    onClick = {
                        onConfirm(current)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TimeSegmentTab(
    label: String,
    valueText: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.primary else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "timeSegBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.onPrimary
        } else {
            NexioTheme.colorScheme.onSurfaceVariantSummary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "timeSegFg",
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .pressSpringClickable(
                pressedScale = 0.96f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote2,
            color = fg.copy(alpha = if (selected) 0.85f else 0.75f),
        )
        NexioText(
            text = valueText,
            style = NexioTheme.textStyles.body1,
            fontWeight = FontWeight.SemiBold,
            color = fg,
        )
    }
}

private fun parseHourMinute(hhmm: String, fallbackH: Int, fallbackM: Int): Pair<Int, Int> {
    val parts = hhmm.split(":")
    if (parts.size != 2) return fallbackH to fallbackM
    val h = parts[0].toIntOrNull()?.coerceIn(0, 23) ?: fallbackH
    val m = parts[1].toIntOrNull()?.coerceIn(0, 59) ?: fallbackM
    return h to m
}

private fun formatHourMinute(hour: Int, minute: Int): String =
    "${hour.coerceIn(0, 23).toString().padStart(2, '0')}:${minute.coerceIn(0, 59).toString().padStart(2, '0')}"

private fun daysInMonth(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
    else -> 30
}

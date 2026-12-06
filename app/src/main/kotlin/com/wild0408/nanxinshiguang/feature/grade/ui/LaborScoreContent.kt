package com.wild0408.nanxinshiguang.feature.grade.ui

import com.wild0408.nanxinshiguang.R
import androidx.compose.ui.res.stringResource

import androidx.compose.runtime.Composable
import com.wild0408.nanxinshiguang.feature.grade.data.LaborOfficialResult
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScore
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreState
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreStatus

@Composable
fun laborOfficialFields(result: LaborOfficialResult): List<Pair<String, String?>> = listOf(
    stringResource(R.string.labor_score_theory) to result.theory,
    stringResource(R.string.labor_score_life) to result.life,
    stringResource(R.string.labor_score_service) to result.service,
    stringResource(R.string.labor_score_major_total) to result.majorTotal,
    stringResource(R.string.labor_score_major_course) to result.majorCourse,
    stringResource(R.string.labor_score_contest) to result.majorContest,
)

@Composable
fun laborLiveFields(score: LaborScore): List<Pair<String, String?>> = listOf(
    stringResource(R.string.labor_score_life) to score.liveLife,
    stringResource(R.string.labor_score_service) to score.liveService,
    stringResource(R.string.labor_score_major_course) to score.liveMajor?.course,
    stringResource(R.string.labor_score_contest) to score.liveMajor?.contest,
    stringResource(R.string.labor_score_major_total) to score.liveMajor?.total,
)

@Composable
fun laborOverviewFields(score: LaborScore): List<Pair<String, String?>> =
    if (score.hasOfficialData) laborOfficialFields(requireNotNull(score.official)).take(4)
    else laborLiveFields(score)

@Composable
fun laborScoreSource(score: LaborScore): String = stringResource(
    if (score.hasOfficialData) R.string.labor_score_official else R.string.labor_score_live,
)

@Composable
fun laborScoreEmptyTitle(state: LaborScoreState): String = stringResource(when (state.status) {
    LaborScoreStatus.NotLoggedIn -> R.string.labor_score_not_bound_title
    LaborScoreStatus.Empty -> R.string.labor_score_empty_title
    LaborScoreStatus.Error -> R.string.labor_score_error_title
    else -> R.string.title_labor_score
})

@Composable
fun laborScoreEmptyMessage(state: LaborScoreState): String = when {
    state.loading -> stringResource(R.string.labor_score_loading)
    state.status == LaborScoreStatus.NotLoggedIn -> state.error ?: stringResource(R.string.labor_score_not_bound)
    state.status == LaborScoreStatus.Empty -> stringResource(R.string.labor_score_empty_detail)
    state.status == LaborScoreStatus.Error -> state.error ?: stringResource(R.string.labor_score_refresh_failed)
    else -> stringResource(R.string.labor_score_query_hint)
}

@Composable
fun laborConfirmationText(value: String): String = when (value.trim()) {
    "是" -> stringResource(R.string.labor_score_confirmed_yes)
    "否" -> stringResource(R.string.labor_score_confirmed_no)
    else -> value.trim().ifBlank { "--" }
}

@Composable
fun laborFiledText(value: String): String = when (value.trim()) {
    "是" -> stringResource(R.string.labor_score_filed_yes)
    "否" -> stringResource(R.string.labor_score_filed_no)
    else -> value.trim().ifBlank { "--" }
}

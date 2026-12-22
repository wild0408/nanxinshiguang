package com.wild0408.nanxinshiguang.feature.grade.data

import kotlinx.serialization.Serializable

enum class InnovationStatusKind { APPROVED, PENDING, REJECTED }

@Serializable
data class InnovationCreditItem(
    val name: String,
    val date: String = "",
    val category1: String = "",
    val category2: String = "",
    val level: String = "",
    val standardScore: String = "",
    val score: String = "",
    val batch: String = "",
    val status: String = "",
) {
    val categoryPath: String
        get() = listOf(category1, category2, level).filter { it.isNotBlank() }.joinToString(" › ")

    val statusKind: InnovationStatusKind
        get() = when {
            status.contains("不通过") || status.contains("驳回") || status.contains("退回") -> InnovationStatusKind.REJECTED
            status.contains("通过") -> InnovationStatusKind.APPROVED
            else -> InnovationStatusKind.PENDING
        }
}

@Serializable
data class InnovationCreditSnapshot(
    val totalScore: String = "0",
    val gradeText: String = "",
    val items: List<InnovationCreditItem> = emptyList(),
    val fetchedAtMillis: Long = 0L,
) {
    val gradeKind: InnovationStatusKind?
        get() = when {
            gradeText.isBlank() -> null
            gradeText.contains("不及格") || gradeText.contains("不合格") -> InnovationStatusKind.REJECTED
            gradeText.contains("及格") || gradeText.contains("合格") || gradeText.contains("通过") -> InnovationStatusKind.APPROVED
            else -> null
        }
}

enum class InnovationCreditStatus { Idle, Loading, Success, Empty, NotLoggedIn, Error }

data class InnovationCreditState(
    val snapshot: InnovationCreditSnapshot? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val status: InnovationCreditStatus = InnovationCreditStatus.Idle,
)

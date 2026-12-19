package com.example.abobaproject.data.model

import com.google.gson.annotations.SerializedName
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

enum class QuestionStatus {
    NOT_ANSWERED,
    WAITING_PARTNER,
    REVEALED
}

data class DailyQuestion(
    val id: String,
    val date: String,
    val questionText: String,
    val myAnswer: String? = null,
    val partnerAnswer: String? = null,
    val status: QuestionStatus = QuestionStatus.NOT_ANSWERED,
    val questionId: String? = null,
    val isPartnerAnswered: Boolean = false
)

data class SubmitAnswerRequest(
    val answer: String
)

data class AnswerQuestionRequestDto(
    val answer: String
)

data class DailyQuestionResponseDto(
    val id: String,
    val questionId: String? = null,
    val text: String,
    val category: String? = null,
    val assignedDate: String? = null,
    val myAnswer: String? = null,
    @SerializedName("isPartnerAnswered") val isPartnerAnswered: Boolean = false,
    val partnerAnswer: String? = null
)

data class QuestionHistoryPageResponse(
    val items: List<DailyQuestionResponseDto> = emptyList(),
    val page: Int = 0,
    val pageSize: Int = 20,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false
)

fun DailyQuestionResponseDto.toDomain(): DailyQuestion {
    val my = myAnswer?.takeIf { it.isNotBlank() }
    val partner = partnerAnswer?.takeIf { it.isNotBlank() }
    val partnerAnswered = isPartnerAnswered || partner != null

    val status = when {
        my != null && partnerAnswered -> QuestionStatus.REVEALED
        my != null -> QuestionStatus.WAITING_PARTNER
        else -> QuestionStatus.NOT_ANSWERED
    }
    val safePartner = if (status == QuestionStatus.REVEALED) partner else null

    return DailyQuestion(
        id = id,
        date = formatAssignedDate(assignedDate),
        questionText = text,
        myAnswer = my,
        partnerAnswer = safePartner,
        status = status,
        questionId = questionId,
        isPartnerAnswered = partnerAnswered
    )
}

private fun formatAssignedDate(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return try {
        OffsetDateTime.parse(raw).toLocalDate()
            .format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    } catch (e: Exception) {
        try {
            LocalDate.parse(raw.take(10))
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
        } catch (e2: Exception) {
            raw.take(10)
        }
    }
}
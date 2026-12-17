package com.example.abobaproject.data.model

enum class QuestionStatus {
    NOT_ANSWERED,     // Никто еще не ответил (или текущий пользователь не ответил)
    WAITING_PARTNER,  // Пользователь ответил, ожидает ответа партнёра
    REVEALED          // Оба ответили, ответы у обоих открыты
}

data class DailyQuestion(
    val id: String,
    val date: String,
    val questionText: String,
    val myAnswer: String? = null,
    val partnerAnswer: String? = null,
    val status: QuestionStatus = QuestionStatus.NOT_ANSWERED
)

data class SubmitAnswerRequest(
    val answer: String
)

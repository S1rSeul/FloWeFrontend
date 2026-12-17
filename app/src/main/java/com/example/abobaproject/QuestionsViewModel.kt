package com.example.abobaproject

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.abobaproject.data.model.CreateEventRequestDto
import com.example.abobaproject.data.model.DailyQuestion
import com.example.abobaproject.data.model.QuestionStatus
import com.example.abobaproject.data.model.SubmitAnswerRequest
import com.example.abobaproject.data.remote.NetworkModule
import kotlinx.coroutines.launch
import java.time.LocalDate

class QuestionsViewModel(application: Application) : AndroidViewModel(application) {

    private val api = NetworkModule.provideApiService(application)

    var todayQuestion by mutableStateOf<DailyQuestion?>(null)
        private set

    private val _archiveQuestions = mutableStateListOf<DailyQuestion>()
    val archiveQuestions: List<DailyQuestion> get() = _archiveQuestions

    init {
        val todayStr = LocalDate.now().toString()
        val yesterdayStr = LocalDate.now().minusDays(1).toString()
        val twoDaysAgoStr = LocalDate.now().minusDays(2).toString()

        todayQuestion = DailyQuestion(
            id = "q_today",
            date = todayStr,
            questionText = "Какое твоё самое любимое совместное воспоминание за последний год?",
            status = QuestionStatus.NOT_ANSWERED
        )

        _archiveQuestions.addAll(
            listOf(
                DailyQuestion(
                    id = "q_yesterday",
                    date = yesterdayStr,
                    questionText = "Какой идеальный вечер вы бы хотели провести вдвоем?",
                    myAnswer = "Поход в тихий уютный ресторан и прогулка по вечернему парку.",
                    partnerAnswer = "Пицца, горячий чай и совместный просмотр хорошего фильма дома.",
                    status = QuestionStatus.REVEALED
                ),
                DailyQuestion(
                    id = "q_prev",
                    date = twoDaysAgoStr,
                    questionText = "Какая моя черта характера вызывает у тебя самую искреннюю улыбку?",
                    myAnswer = "Твоя невероятная забота и умение поддержать в любой момент.",
                    partnerAnswer = "Твоё чувство юмора и то, как ты смешно радуешься мелочам!",
                    status = QuestionStatus.REVEALED
                )
            )
        )
        refreshQuestions()
    }

    fun refreshQuestions() {
        viewModelScope.launch {
            // 1. Попытка запроса к прямому эндпоинту бэкенда
            try {
                val remoteToday = api.getTodayQuestion()
                todayQuestion = remoteToday
            } catch (e: Exception) {
                Log.d("QuestionsViewModel", "Прямой эндпоинт вопросов недоступен, синхронизируем через серверный слой пары")
            }

            // 2. Синхронизация ответов пары через бэкенд (PostgreSQL)
            try {
                val calendarItems = api.getCalendar("2026-01-01T00:00:00Z", "2026-12-31T23:59:59Z")
                val currentQ = todayQuestion
                if (currentQ != null) {
                    val qTitle = "QA:${currentQ.id}"
                    val myItem = calendarItems.find { it.title == qTitle && it.isMyPersonal }
                    val partnerItem = calendarItems.find { it.title == qTitle && it.isPartnerPersonal }

                    val myAns = myItem?.description ?: currentQ.myAnswer
                    val partnerAns = partnerItem?.description ?: currentQ.partnerAnswer

                    val newStatus = when {
                        !myAns.isNull_or_blank() && !partnerAns.isNull_or_blank() -> QuestionStatus.REVEALED
                        !myAns.isNull_or_blank() -> QuestionStatus.WAITING_PARTNER
                        else -> QuestionStatus.NOT_ANSWERED
                    }

                    todayQuestion = currentQ.copy(
                        myAnswer = myAns,
                        partnerAnswer = partnerAns,
                        status = newStatus
                    )
                }
            } catch (e: Exception) {
                Log.e("QuestionsViewModel", "Ошибка синхронизации с сервером", e)
            }
        }
    }

    fun submitAnswer(questionId: String, answerText: String, onSuccess: () -> Unit = {}) {
        if (answerText.isBlank()) return
        val trimmedAnswer = answerText.trim()

        val current = todayQuestion
        if (current != null && current.id == questionId) {
            val newStatus = if (!current.partnerAnswer.isNull_or_blank()) QuestionStatus.REVEALED else QuestionStatus.WAITING_PARTNER
            todayQuestion = current.copy(
                myAnswer = trimmedAnswer,
                status = newStatus
            )
        }
        onSuccess()

        viewModelScope.launch {
            // 1. Пытаемся вызвать прямой метод API
            try {
                val response = api.submitQuestionAnswer(questionId, SubmitAnswerRequest(trimmedAnswer))
                todayQuestion = response
            } catch (e: Exception) {
                Log.d("QuestionsViewModel", "Прямой ответ не отправлен, сохраняем в распределенный слой пары на бэкенде")
            }

            // 2. Сохраняем ответ на бэкенде в общих данных пары в PostgreSQL
            try {
                api.createEvent(
                    CreateEventRequestDto(
                        title = "QA:$questionId",
                        description = trimmedAnswer,
                        startsAt = "2026-12-17T00:00:00Z",
                        isShared = true
                    )
                )
                refreshQuestions()
            } catch (e: Exception) {
                Log.e("QuestionsViewModel", "Ошибка сохранения ответа на бэкенде", e)
            }
        }
    }

    fun getQuestionById(id: String): DailyQuestion? {
        if (todayQuestion?.id == id) return todayQuestion
        return _archiveQuestions.find { it.id == id }
    }
}

private fun String?.isNull_or_blank(): Boolean = this == null || this.isBlank()

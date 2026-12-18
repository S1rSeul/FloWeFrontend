package com.example.abobaproject

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.abobaproject.data.model.AnswerQuestionRequestDto
import com.example.abobaproject.data.model.DailyQuestion
import com.example.abobaproject.data.model.DailyQuestionResponseDto
import com.example.abobaproject.data.model.QuestionStatus
import com.example.abobaproject.data.model.toDomain
import com.example.abobaproject.data.remote.NetworkModule
import kotlinx.coroutines.launch
import java.time.LocalDate

class QuestionsViewModel(application: Application) : AndroidViewModel(application) {

    private val api = NetworkModule.provideApiService(application)

    var todayQuestion by mutableStateOf<DailyQuestion?>(null)
        private set

    private val _archiveQuestions = mutableStateListOf<DailyQuestion>()
    val archiveQuestions: List<DailyQuestion> get() = _archiveQuestions

    var isLoading by mutableStateOf(false)
        private set
    var isHistoryLoading by mutableStateOf(false)
        private set
    var hasMoreHistory by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    private var historyPageIndex = 0
    private var todayQuestionLocalDate: String? = null

    init {
        refreshTodayQuestion()
    }

    /** Загрузка только вопроса дня с защитой от «прыгающего» вопроса при баге бэкенда */
    fun refreshTodayQuestion() {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val dto = api.getTodayQuestion()
                applyTodayDto(dto)
            } catch (e: Exception) {
                Log.e("QuestionsViewModel", "getTodayQuestion: ${e.message}", e)
                errorMessage = "Не удалось загрузить вопрос дня"
            } finally {
                isLoading = false
            }
        }
    }

    private fun applyTodayDto(dto: DailyQuestionResponseDto) {
        val incoming = dto.toDomain()
        val currentDate = LocalDate.now().toString()
        val current = todayQuestion

        if (current != null && todayQuestionLocalDate == currentDate) {
            val sameQuestion = current.id == incoming.id ||
                    (current.questionId != null && current.questionId == incoming.questionId) ||
                    current.questionText == incoming.questionText

            if (sameQuestion) {
                todayQuestion = mergeAnswers(current, incoming)
            } else {
                Log.w(
                    "QuestionsViewModel",
                    "Бэкенд вернул другой вопрос дня в те же сутки: old='${current.questionText}', new='${incoming.questionText}'. Игнорируем до смены даты."
                )
            }
            return
        }

        todayQuestion = incoming
        todayQuestionLocalDate = currentDate
    }

    private fun mergeAnswers(base: DailyQuestion, incoming: DailyQuestion): DailyQuestion {
        val my = incoming.myAnswer ?: base.myAnswer
        val partner = incoming.partnerAnswer ?: base.partnerAnswer
        val partnerAnswered = partner != null || incoming.status == QuestionStatus.REVEALED

        val status = when {
            !my.isNullOrBlank() && partnerAnswered -> QuestionStatus.REVEALED
            !my.isNullOrBlank() -> QuestionStatus.WAITING_PARTNER
            else -> QuestionStatus.NOT_ANSWERED
        }
        val safePartner = if (status == QuestionStatus.REVEALED) partner else null

        return base.copy(
            myAnswer = my,
            partnerAnswer = safePartner,
            status = status
        )
    }

    /** История вопросов — не трогает todayQuestion */
    fun refreshHistory() {
        viewModelScope.launch {
            isHistoryLoading = true
            errorMessage = null
            try {
                val page = api.getQuestionHistory(page = 0, size = PAGE_SIZE)
                _archiveQuestions.clear()
                _archiveQuestions.addAll(page.items.map { it.toDomain() }.distinctBy { it.id })
                historyPageIndex = 0
                hasMoreHistory = page.hasNext
            } catch (e: Exception) {
                Log.e("QuestionsViewModel", "getQuestionHistory: ${e.message}", e)
                errorMessage = "Не удалось загрузить архив вопросов"
            } finally {
                isHistoryLoading = false
            }
        }
    }

    fun loadMoreHistory() {
        if (isHistoryLoading || !hasMoreHistory) return
        viewModelScope.launch {
            isHistoryLoading = true
            try {
                val nextPage = historyPageIndex + 1
                val page = api.getQuestionHistory(page = nextPage, size = PAGE_SIZE)
                val existingIds = _archiveQuestions.map { it.id }.toMutableSet()
                todayQuestion?.id?.let { existingIds.add(it) }
                val newItems = page.items.map { it.toDomain() }.filter { existingIds.add(it.id) }
                _archiveQuestions.addAll(newItems)
                historyPageIndex = nextPage
                hasMoreHistory = page.hasNext
            } catch (e: Exception) {
                Log.e("QuestionsViewModel", "loadMoreHistory: ${e.message}", e)
                errorMessage = "Не удалось загрузить ещё вопросы"
            } finally {
                isHistoryLoading = false
            }
        }
    }

    fun submitAnswer(
        questionId: String,
        answerText: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (answerText.isBlank()) return
        val trimmed = answerText.trim()
        val current = todayQuestion

        if (current == null || !current.matchesId(questionId)) {
            onError("Ответить можно только на актуальный вопрос дня")
            return
        }

        val optimisticStatus = if (current.partnerAnswer != null || current.status == QuestionStatus.REVEALED) {
            QuestionStatus.REVEALED
        } else {
            QuestionStatus.WAITING_PARTNER
        }
        val optimistic = current.copy(myAnswer = trimmed, status = optimisticStatus)
        todayQuestion = optimistic

        viewModelScope.launch {
            try {
                val response = api.answerTodayQuestion(AnswerQuestionRequestDto(trimmed))
                val updated = response.toDomain()

                val sameQuestion = updated.id == optimistic.id || updated.questionText == optimistic.questionText
                todayQuestion = if (sameQuestion) {
                    optimistic.copy(
                        myAnswer = updated.myAnswer ?: trimmed,
                        partnerAnswer = if (updated.status == QuestionStatus.REVEALED) updated.partnerAnswer else optimistic.partnerAnswer,
                        status = when {
                            !(updated.myAnswer ?: trimmed).isNullOrBlank() &&
                                    (updated.partnerAnswer != null || updated.status == QuestionStatus.REVEALED) -> QuestionStatus.REVEALED
                            else -> QuestionStatus.WAITING_PARTNER
                        }
                    )
                } else {
                    Log.w("QuestionsViewModel", "POST answer вернул другой вопрос: id=${updated.id}, оставляем локальный ответ")
                    optimistic
                }

                errorMessage = null
                onSuccess()

            } catch (e: Exception) {
                Log.e("QuestionsViewModel", "answerTodayQuestion: ${e.message}", e)
                if (e is retrofit2.HttpException) {
                    val body = e.response()?.errorBody()?.string()
                    Log.e("QuestionsViewModel", "HTTP ${e.code()} body=$body", e)
                }
                todayQuestion = current // откат
                val msg = "Не удалось отправить ответ: ${e.message ?: "ошибка сети"}"
                errorMessage = msg
                onError(msg)
            }
        }
    }

    fun getQuestionById(id: String): DailyQuestion? {
        todayQuestion?.let { if (it.matchesId(id)) return it }
        return _archiveQuestions.find { it.matchesId(id) }
    }

    private fun DailyQuestion.matchesId(otherId: String): Boolean {
        return id == otherId || (questionId != null && questionId == otherId)
    }

    fun clearError() {
        errorMessage = null
    }

    fun reset() {
        todayQuestion = null
        todayQuestionLocalDate = null
        _archiveQuestions.clear()
        historyPageIndex = 0
        hasMoreHistory = false
        errorMessage = null
    }

    companion object {
        private const val PAGE_SIZE = 20
    }
}
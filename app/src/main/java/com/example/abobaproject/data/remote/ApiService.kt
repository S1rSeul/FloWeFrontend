package com.example.abobaproject.data.remote

import com.example.abobaproject.data.model.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): AuthResponse

    @POST("auth/logout")
    suspend fun logout()

    @GET("couples/me")
    suspend fun getCoupleStatus(): CoupleResponse

    @POST("couples")
    suspend fun createCouple(@Body request: CreateCoupleRequest): CoupleResponse

    @POST("couples/join")
    suspend fun joinCouple(@Body request: JoinCoupleRequest): CoupleResponse

    @GET("tasks")
    suspend fun getTasks(
        @Query("sort") sort: String? = null,
        @Query("order") order: String? = null,
        @Query("limit") limit: Int? = null,
        @Query("cursor") cursor: String? = null
    ): TaskListResponse

    @POST("tasks")
    suspend fun createTask(@Body request: CreateTaskRequest): TaskResponse

    @GET("tasks/{id}")
    suspend fun getTaskById(@Path("id") id: String): TaskResponse

    @PATCH("tasks/{id}")
    suspend fun updateTask(
        @Path("id") id: String,
        @Body request: UpdateTaskRequest
    ): TaskResponse

    @DELETE("tasks/{id}")
    suspend fun deleteTask(@Path("id") id: String): Response<Unit>

    @PATCH("tasks/{id}/status")
    suspend fun updateTaskStatus(
        @Path("id") id: String,
        @Body request: UpdateTaskStatusRequest
    ): TaskResponse

    @GET("couples/me/members")
    suspend fun getMembers(): List<MemberResponse>

    @GET("calendar")
    suspend fun getCalendar(
        @Query("from") from: String,
        @Query("to") to: String
    ): List<CalendarItemDto>

    @POST("events")
    suspend fun createEvent(@Body request: CreateEventRequestDto): EventResponseDto

    @DELETE("events/{id}")
    suspend fun deleteEvent(@Path("id") eventId: String): Response<Unit>

    @PATCH("events/{id}")
    suspend fun updateEvent(
        @Path("id") eventId: String,
        @Body request: UpdateEventRequestDto
    ): EventResponseDto

    // --- M-03: Накопительные счета ---
    @GET("savings")
    suspend fun getSavingsAccounts(): List<SavingsAccountResponse>

    @POST("savings")
    suspend fun createSavingsAccount(@Body request: CreateSavingsAccountRequest): SavingsAccountResponse

    @GET("savings/{id}")
    suspend fun getSavingsAccountById(@Path("id") id: String): SavingsAccountResponse

    @PATCH("savings/{id}")
    suspend fun updateSavingsAccount(
        @Path("id") id: String,
        @Body request: UpdateSavingsAccountRequest
    ): SavingsAccountResponse

    @DELETE("savings/{id}")
    suspend fun deleteSavingsAccount(@Path("id") id: String): Response<Unit>

    @POST("savings/{id}/deposit")
    suspend fun depositToSavings(
        @Path("id") id: String,
        @Body request: DepositRequest
    ): SavingsAccountResponse

    // --- M-02: Сводка расходов ---
    @GET("expenses/summary")
    suspend fun getExpenseSummary(
        @Query("from") from: String,
        @Query("to") to: String
    ): ExpenseSummaryResponse

    // --- M-01 & M-05: Расходы ---
    @GET("expenses")
    suspend fun getExpenses(
        @Query("category") category: String? = null,
        @Query("limit") limit: Int? = null,
        @Query("cursor") cursor: String? = null
    ): ExpenseHistoryResponse // ТЕПЕРЬ возвращаем объект, а не список!

    @POST("expenses")
    suspend fun createExpense(@Body request: CreateExpenseRequest): ExpenseResponse

    @PATCH("expenses/{id}") // ДОБАВЛЕН МЕТОД ДЛЯ РЕДАКТИРОВАНИЯ
    suspend fun updateExpense(
        @Path("id") id: String,
        @Body request: UpdateExpenseRequest
    ): ExpenseResponse

    @DELETE("expenses/{id}")
    suspend fun deleteExpense(@Path("id") id: String): Response<Unit>

    // --- M-04: Бюджеты ---
    @GET("budgets")
    suspend fun getBudgets(): List<BudgetResponse>

    @POST("budgets")
    suspend fun createBudget(@Body request: CreateBudgetRequest): BudgetResponse

    @PATCH("budgets/{id}")
    suspend fun updateBudget(
        @Path("id") id: String,
        @Body request: UpdateBudgetRequest
    ): BudgetResponse
    @DELETE("budgets/{id}")
    suspend fun deleteBudget(@Path("id") id: String): Response<Unit>

    // --- Questions: Вопрос дня ---
    @GET("questions/today")
    suspend fun getTodayQuestion(): DailyQuestionResponseDto

    @POST("questions/today/answer")
    suspend fun answerTodayQuestion(
        @Body request: AnswerQuestionRequestDto
    ): DailyQuestionResponseDto

    @GET("questions/history")
    suspend fun getQuestionHistory(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): QuestionHistoryPageResponse
}

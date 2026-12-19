package com.example.abobaproject

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.abobaproject.data.local.TokenManager
import com.example.abobaproject.ui.theme.AbobaProjectTheme
import kotlinx.coroutines.flow.firstOrNull

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AbobaProjectTheme {
                val navController = rememberNavController()
                val sharedExpenseViewModel: ExpenseViewModel = viewModel()
                val sharedSavingsViewModel: SavingsViewModel = viewModel()
                val sharedBudgetViewModel: BudgetViewModel = viewModel()
                val sharedQuestionsViewModel: QuestionsViewModel = viewModel()

                NavHost(
                    navController = navController,
                    startDestination = Screen.Splash.route
                ) {
                    // 0. Splash — проверка авто-логина (AND-08)
                    composable(Screen.Splash.route) {
                        val context = LocalContext.current
                        val tokenManager = remember { TokenManager(context) }

                        LaunchedEffect(Unit) {
                            val token = tokenManager.accessTokenFlow.firstOrNull()
                            val nextRoute = if (token != null) Screen.Routing.route else Screen.Auth.route
                            navController.navigate(nextRoute) {
                                popUpTo(Screen.Splash.route) { inclusive = true }
                            }
                        }

                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    // 1. Экран входа/регистрации
                    composable(Screen.Auth.route) {
                        AuthScreen(
                            onAuthSuccess = {
                                sharedQuestionsViewModel.reset()
                                navController.navigate(Screen.Routing.route) {
                                    popUpTo(Screen.Auth.route) { inclusive = true }
                                }
                            }
                        )
                    }

                    // 2. Роутинг по состоянию пары (AND-14)
                    composable(Screen.Routing.route) {
                        val spaceViewModel: SpaceViewModel = viewModel()

                        LaunchedEffect(Unit) {
                            spaceViewModel.checkSpaceStatus()
                        }

                        when (val state = spaceViewModel.spaceState) {
                            is SpaceState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                            is SpaceState.NoSpace -> {
                                LaunchedEffect(state) {
                                    navController.navigate(Screen.NoSpace.route) {
                                        popUpTo(Screen.Routing.route) { inclusive = true }
                                    }
                                }
                            }
                            is SpaceState.WaitingPartner -> {
                                LaunchedEffect(state) {
                                    val code = state.couple.inviteCode ?: ""
                                    navController.navigate(Screen.WaitingPartner.createRoute(code)) {
                                        popUpTo(Screen.Routing.route) { inclusive = true }
                                    }
                                }
                            }
                            is SpaceState.Active -> {
                                LaunchedEffect(state) {
                                    navController.navigate(Screen.TaskList.route) {
                                        popUpTo(Screen.Routing.route) { inclusive = true }
                                    }
                                }
                            }
                            is SpaceState.Error -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Ошибка: ${state.message}")
                                }
                            }
                        }
                    }

                    // 3. Экран "Нет пространства" (AND-11)
                    composable(Screen.NoSpace.route) {
                        val spaceViewModel: SpaceViewModel = viewModel()
                        NoSpaceScreen(
                            spaceViewModel = spaceViewModel,
                            onSpaceReady = {
                                when (val st = spaceViewModel.spaceState) {
                                    is SpaceState.WaitingPartner -> {
                                        val code = st.couple.inviteCode ?: ""
                                        navController.navigate(Screen.WaitingPartner.createRoute(code)) {
                                            popUpTo(Screen.NoSpace.route) { inclusive = true }
                                        }
                                    }
                                    is SpaceState.Active -> {
                                        navController.navigate(Screen.TaskList.route) {
                                            popUpTo(Screen.NoSpace.route) { inclusive = true }
                                        }
                                    }
                                    else -> Unit
                                }
                            },
                            onScanQrClick = {
                                navController.navigate(Screen.QrScanner.route)
                            },
                            onLogoutClick = {
                                spaceViewModel.logout {
                                    sharedQuestionsViewModel.reset()
                                    navController.navigate(Screen.Auth.route) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            }
                        )
                    }

                    // 4. Экран ожидания партнёра (AND-13)
                    composable(
                        route = Screen.WaitingPartner.route,
                        arguments = listOf(navArgument("inviteCode") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val inviteCode = backStackEntry.arguments?.getString("inviteCode") ?: ""
                        val spaceViewModel: SpaceViewModel = viewModel()
                        WaitingPartnerScreen(
                            inviteCode = inviteCode,
                            spaceViewModel = spaceViewModel,
                            onPartnerConnected = {
                                navController.navigate(Screen.TaskList.route) {
                                    popUpTo(Screen.WaitingPartner.route) { inclusive = true }
                                }
                            },
                            onLogoutClick = {
                                spaceViewModel.logout {
                                    sharedQuestionsViewModel.reset()
                                    navController.navigate(Screen.Auth.route) { popUpTo(0) { inclusive = true } }
                                }
                            }
                        )
                    }

                    // 5. Экран после подключения (AND-21)
                    composable(Screen.SpaceConnected.route) {
                        val taskViewModel: TaskViewModel = viewModel()
                        SpaceConnectedScreen(
                            isPartnerOnline = taskViewModel.isPartnerOnline,
                            onNavigateToTasks = {
                                navController.navigate(Screen.TaskList.route) {
                                    popUpTo(Screen.SpaceConnected.route) { inclusive = true }
                                }
                            }
                        )
                    }

                    // 6. Список задач (AND-22)
                    composable(Screen.TaskList.route) {
                        val taskViewModel: TaskViewModel = viewModel()
                        val spaceViewModel: SpaceViewModel = viewModel()

                        TaskListScreen(
                            taskViewModel = taskViewModel,
                            onCreateTaskClick = { navController.navigate(Screen.CreateTask.route) },
                            onTaskClick = { taskId -> navController.navigate(Screen.TaskDetail.createRoute(taskId)) },
                            onLogoutClick = {
                                spaceViewModel.logout {
                                    sharedQuestionsViewModel.reset()
                                    navController.navigate(Screen.Auth.route) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            },
                            onCalendarClick = { navController.navigate(Screen.Calendar.route) },
                            onSavingsClick = { navController.navigate(Screen.SavingsList.route) },
                            onSummaryClick = { navController.navigate(Screen.Main.route) },
                            onExpensesClick = { navController.navigate(Screen.ExpenseHistory.route) },
                            onBudgetsClick = { navController.navigate(Screen.Budgets.route) }
                        )
                    }

                    // 7. Создание задачи (AND-23)
                    composable(Screen.CreateTask.route) {
                        val taskViewModel: TaskViewModel = viewModel()

                        CreateTaskScreen(
                            onTaskCreated = { title, description, deadlineMillis, assignee ->
                                taskViewModel.addTask(title, description, deadlineMillis, assignee)
                                navController.popBackStack()
                            },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 8. Детали задачи (AND-24)
                    composable(
                        route = Screen.TaskDetail.route,
                        arguments = listOf(navArgument("taskId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val taskId = backStackEntry.arguments?.getString("taskId") ?: ""
                        val taskViewModel: TaskViewModel = viewModel()

                        TaskDetailScreen(
                            taskId = taskId,
                            taskViewModel = taskViewModel,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 9. Главный экран (Сводка расходов M-02 + Вопрос дня)
                    composable(Screen.Main.route) {
                        val spaceViewModel: SpaceViewModel = viewModel()

                        LaunchedEffect(Unit) {
                            sharedQuestionsViewModel.refreshTodayQuestion()
                        }

                        MainScreen(
                            expenseViewModel = sharedExpenseViewModel,
                            questionsViewModel = sharedQuestionsViewModel,
                            onAnswerQuestionClick = { questionId ->
                                navController.navigate(Screen.AnswerInput.createRoute(questionId))
                            },
                            onQuestionRevealClick = { questionId ->
                                navController.navigate(Screen.QuestionReveal.createRoute(questionId))
                            },
                            onQuestionArchiveClick = {
                                navController.navigate(Screen.QuestionArchive.route)
                            },
                            onLogoutClick = {
                                spaceViewModel.logout {
                                    sharedQuestionsViewModel.reset()
                                    navController.navigate(Screen.Auth.route) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            },
                            onBackClick = {
                                if (!navController.popBackStack()) {
                                    navController.navigate(Screen.TaskList.route)
                                }
                            }
                        )
                    }

                    // 10. Сканер QR-кода (AND-17)
                    composable(Screen.QrScanner.route) {
                        val spaceViewModel: SpaceViewModel = viewModel()

                        QrScannerScreen(
                            onQrScanned = { scannedCode ->
                                Log.d("MainActivity", "QR отсканирован: $scannedCode")
                                spaceViewModel.joinCouple(scannedCode)
                            },
                            onBackClick = { navController.popBackStack() }
                        )

                        LaunchedEffect(spaceViewModel.spaceState) {
                            val st = spaceViewModel.spaceState
                            if (st is SpaceState.Active || st is SpaceState.WaitingPartner) {
                                navController.navigate(Screen.TaskList.route) {
                                    popUpTo(Screen.QrScanner.route) { inclusive = true }
                                }
                            }
                        }
                    }

                    // 11. Создание события календаря
                    composable(Screen.CreateEvent.route) {
                        val calendarViewModel: CalendarViewModel = viewModel()
                        CreateEventScreen(
                            onEventCreated = { title, desc, start, end ->
                                calendarViewModel.addEvent(title, desc, start, end) {
                                    navController.popBackStack()
                                }
                            },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 12. Календарь
                    composable(Screen.Calendar.route) {
                        val calendarViewModel: CalendarViewModel = viewModel()

                        CalendarScreen(
                            viewModel = calendarViewModel,
                            onTaskClick = { taskId ->
                                navController.navigate(Screen.TaskDetail.createRoute(taskId))
                            },
                            onEventClick = { eventId -> navController.navigate(Screen.EditEvent.createRoute(eventId)) },
                            onCreateEventClick = {
                                navController.navigate(Screen.CreateEvent.route)
                            },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 13. Редактирование события
                    composable(
                        route = Screen.EditEvent.route,
                        arguments = listOf(navArgument("eventId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val calendarViewModel: CalendarViewModel = viewModel()
                        val eventId = backStackEntry.arguments?.getString("eventId") ?: ""
                        val event = calendarViewModel.getEventById(eventId)

                        EditEventScreen(
                            event = event,
                            onSaveClick = { title, desc, start, end ->
                                calendarViewModel.updateEvent(eventId, title, desc, start, end) {
                                    navController.popBackStack()
                                }
                            },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 14. Накопительные счета (M-03)
                    composable(Screen.SavingsList.route) {
                        SavingsListScreen(
                            viewModel = sharedSavingsViewModel,
                            onCreateClick = { navController.navigate(Screen.CreateSavings.route) },
                            onAccountClick = { _ -> },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 15. Создание накопительного счета
                    composable(Screen.CreateSavings.route) {
                        CreateEditSavingsScreen(
                            onSave = { name, amount, currency ->
                                sharedSavingsViewModel.createAccount(name, amount, currency) {
                                    navController.popBackStack()
                                }
                            },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 16. Создание расхода (M-01-FE-01)
                    composable(Screen.CreateExpense.route) {
                        CreateExpenseScreen(
                            expenseViewModel = sharedExpenseViewModel,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 17. История расходов (M-05-FE-01)
                    composable(Screen.ExpenseHistory.route) {
                        ExpenseHistoryScreen(
                            expenseViewModel = sharedExpenseViewModel,
                            onCreateExpenseClick = { navController.navigate(Screen.CreateExpense.route) },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 18. Бюджеты и лимиты (M-04-FE-01)
                    composable(Screen.Budgets.route) {
                        BudgetListScreen(
                            budgetViewModel = sharedBudgetViewModel,
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 19. Ввод ответа на вопрос дня
                    composable(
                        route = Screen.AnswerInput.route,
                        arguments = listOf(navArgument("questionId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val questionId = backStackEntry.arguments?.getString("questionId") ?: ""
                        AnswerInputScreen(
                            questionId = questionId,
                            questionsViewModel = sharedQuestionsViewModel,
                            onAnswerSubmitted = {
                                navController.navigate(Screen.QuestionReveal.createRoute(questionId)) {
                                    popUpTo(Screen.AnswerInput.route) { inclusive = true }
                                }
                            },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 20. Раскрытие ответов / Ожидание партнера
                    composable(
                        route = Screen.QuestionReveal.route,
                        arguments = listOf(navArgument("questionId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val questionId = backStackEntry.arguments?.getString("questionId") ?: ""
                        QuestionRevealScreen(
                            questionId = questionId,
                            questionsViewModel = sharedQuestionsViewModel,
                            onBackClick = { navController.popBackStack() },
                            onAnswerClick = { qId ->
                                navController.navigate(Screen.AnswerInput.createRoute(qId))
                            }
                        )
                    }

                    // 21. Архив вопросов
                    composable(Screen.QuestionArchive.route) {
                        QuestionArchiveScreen(
                            questionsViewModel = sharedQuestionsViewModel,
                            onQuestionClick = { questionId ->
                                navController.navigate(Screen.QuestionDetail.createRoute(questionId))
                            },
                            onBackClick = { navController.popBackStack() }
                        )
                    }

                    // 22. Детали вопроса из истории
                    composable(
                        route = Screen.QuestionDetail.route,
                        arguments = listOf(navArgument("questionId") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val questionId = backStackEntry.arguments?.getString("questionId") ?: ""
                        QuestionDetailScreen(
                            questionId = questionId,
                            questionsViewModel = sharedQuestionsViewModel,
                            onAnswerClick = { qId ->
                                navController.navigate(Screen.AnswerInput.createRoute(qId))
                            },
                            onBackClick = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}

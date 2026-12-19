package com.example.abobaproject

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.abobaproject.data.model.DailyQuestion
import com.example.abobaproject.data.model.QuestionStatus

enum class ArchiveFilter(val label: String) {
    ALL("Все"),
    REVEALED("Раскрытые"),
    IN_PROGRESS("В процессе")
}

// Экран «Архив вопросов»
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionArchiveScreen(
    questionsViewModel: QuestionsViewModel,
    onQuestionClick: (String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(ArchiveFilter.ALL) }

    LaunchedEffect(Unit) {
        questionsViewModel.refreshHistory()
    }

    val allQuestions = (listOfNotNull(questionsViewModel.todayQuestion) +
            questionsViewModel.archiveQuestions).distinctBy { it.id }

    val filteredQuestions = when (selectedFilter) {
        ArchiveFilter.ALL -> allQuestions
        ArchiveFilter.REVEALED -> allQuestions.filter { it.status == QuestionStatus.REVEALED }
        ArchiveFilter.IN_PROGRESS -> allQuestions.filter { it.status != QuestionStatus.REVEALED }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Архив вопросов") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ArchiveFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (questionsViewModel.isLoading && allQuestions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (filteredQuestions.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "В архиве пока нет вопросов",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredQuestions, key = { it.id }) { question ->
                        ArchiveQuestionCard(
                            question = question,
                            onClick = { onQuestionClick(question.id) }
                        )
                    }

                    if (questionsViewModel.hasMoreHistory) {
                        item(key = "load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (questionsViewModel.isHistoryLoading) {
                                    CircularProgressIndicator()
                                } else {
                                    OutlinedButton(
                                        onClick = { questionsViewModel.loadMoreHistory() }
                                    ) {
                                        Text("Загрузить ещё")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArchiveQuestionCard(
    question: DailyQuestion,
    onClick: () -> Unit
) {
    // Выбираем бейдж статуса
    val (statusLabel, statusBg, statusTextColor) = when {
        question.status == QuestionStatus.REVEALED ->
            Triple("Раскрыто 🎉", Color(0xFFE8F5E9), Color(0xFF2E7D32))

        question.status == QuestionStatus.WAITING_PARTNER ->
            Triple("Ожидание ⏳", Color(0xFFFFF3E0), Color(0xFFE65100))

        question.isPartnerAnswered ->
            Triple("Партнёр ответил", Color(0xFFE3F2FD), Color(0xFF1565C0))

        else ->
            Triple(
                "Не отвечено",
                MaterialTheme.colorScheme.surface,
                MaterialTheme.colorScheme.onSurfaceVariant
            )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = question.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusBg
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusTextColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = question.questionText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            ArchiveAnswersBlock(question)
        }
    }
}

@Composable
private fun ArchiveAnswersBlock(question: DailyQuestion) {
    val my = question.myAnswer?.takeIf { it.isNotBlank() }
    val partner = question.partnerAnswer?.takeIf { it.isNotBlank() }

    if (my == null && partner == null) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Text(
                text = if (question.isPartnerAnswered) {
                    "Партнёр ответил — ответьте, чтобы увидеть"
                } else {
                    "Ответов пока нет"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (my != null) {
            ArchiveAnswerLine(
                label = "Наш ответ",
                text = my,
                container = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        if (partner != null) {
            ArchiveAnswerLine(
                label = "Ответ партнёра",
                text = partner,
                container = Color(0xFFE8F5E9),
                contentColor = Color(0xFF1B5E20)
            )
        } else if (my != null) {
            Text(
                text = "Партнёр пока не ответил ⏳",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun ArchiveAnswerLine(
    label: String,
    text: String,
    container: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = container,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.75f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor
            )
        }
    }
}
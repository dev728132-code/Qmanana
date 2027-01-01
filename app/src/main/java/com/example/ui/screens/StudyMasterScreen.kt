package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.NexoraUiState
import com.example.data.StudyCurriculum
import com.example.ui.components.NexoraCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.NexoraThemeExtras

@Composable
fun StudyMasterScreen(
    state: NexoraUiState,
    onSelectClass: (Int) -> Unit,
    onSelectSubject: (String) -> Unit,
    onSelectSubTab: (Int) -> Unit,
    onToggleChapter: (String, String) -> Unit,
    onAddTimetableSlot: (String, String, String, String) -> Unit,
    onDeleteTimetableSlot: (String) -> Unit,
    onExplainTopic: (String) -> Unit,
    onGenerateAiQuiz: (String) -> Unit,
    onGenerateAiFlashcards: (String) -> Unit,
    onClearAiOutputs: () -> Unit,
    onSaveExplanationToNotes: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val subjects = remember(state.selectedClassLevel) {
        StudyCurriculum.subjectsForClass(state.selectedClassLevel)
    }
    val tabs = listOf("Chapters", "Quiz", "Cards", "Schedule")
    var showAddSlotDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        // Header & Class Selector
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Study Master", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "CBSE Class 6–12 · Live AI Tutor, Quizzes & Flashcards",
                        style = MaterialTheme.typography.bodySmall,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                }
                StatusPill(
                    label = "CLASS ${state.selectedClassLevel}",
                    dotColor = NexoraThemeExtras.colors.accentViolet
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StudyCurriculum.classLevels) { level ->
                    FilterChip(
                        selected = state.selectedClassLevel == level,
                        onClick = { onSelectClass(level) },
                        label = { Text("Class $level") },
                        modifier = Modifier.testTag("study_class_$level")
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(subjects) { subject ->
                    FilterChip(
                        selected = state.selectedSubject == subject,
                        onClick = { onSelectSubject(subject) },
                        label = { Text(subject) }
                    )
                }
            }
        }

        PrimaryTabRow(selectedTabIndex = state.activeStudySubTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = state.activeStudySubTab == idx,
                    onClick = { onSelectSubTab(idx) },
                    text = { Text(label, maxLines = 1) }
                )
            }
        }

        when (state.activeStudySubTab) {
            0 -> ChaptersTab(
                state = state,
                onToggleChapter = onToggleChapter,
                onExplainTopic = onExplainTopic,
                onClearAiOutputs = onClearAiOutputs,
                onSaveToNotes = onSaveExplanationToNotes
            )
            1 -> QuizTab(
                state = state,
                onGenerateAiQuiz = onGenerateAiQuiz,
                onClearAiOutputs = onClearAiOutputs
            )
            2 -> FlashcardsTab(
                state = state,
                onGenerateAiFlashcards = onGenerateAiFlashcards,
                onClearAiOutputs = onClearAiOutputs
            )
            else -> TimetableTab(
                state = state,
                onOpenAdd = { showAddSlotDialog = true },
                onDelete = onDeleteTimetableSlot
            )
        }
    }

    if (showAddSlotDialog) {
        var day by remember { mutableStateOf("Fri") }
        var time by remember { mutableStateOf("17:00 – 17:45") }
        var subj by remember { mutableStateOf(state.selectedSubject) }
        var focus by remember { mutableStateOf("Practice questions") }

        AlertDialog(
            onDismissRequest = { showAddSlotDialog = false },
            title = { Text("Add Study Slot") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = day, onValueChange = { day = it }, label = { Text("Day") }, singleLine = true)
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("Time block") }, singleLine = true)
                    OutlinedTextField(value = subj, onValueChange = { subj = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = focus, onValueChange = { focus = it }, label = { Text("Focus topic") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddTimetableSlot(day, time, subj, focus)
                    showAddSlotDialog = false
                }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddSlotDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChaptersTab(
    state: NexoraUiState,
    onToggleChapter: (String, String) -> Unit,
    onExplainTopic: (String) -> Unit,
    onClearAiOutputs: () -> Unit,
    onSaveToNotes: (String, String) -> Unit
) {
    val chapters = remember(state.selectedClassLevel, state.selectedSubject) {
        StudyCurriculum.chaptersFor(state.selectedClassLevel, state.selectedSubject)
    }
    var expandedId by remember { mutableStateOf<String?>(chapters.firstOrNull()?.id) }
    var doubtTopic by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexoraCard(
                borderColor = NexoraThemeExtras.colors.accentBlue.copy(alpha = 0.45f),
                contentPadding = 14.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("AI Doubt Solver & Concept Tutor", style = MaterialTheme.typography.titleSmall)
                    StatusPill(label = state.language.shortCode, dotColor = NexoraThemeExtras.colors.accentCyan)
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = doubtTopic,
                    onValueChange = { doubtTopic = it },
                    label = { Text("Ask any ${state.selectedSubject} topic or formula") },
                    placeholder = { Text("e.g., Quadratic formula or Newton's 2nd Law") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_ai_topic_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val q = doubtTopic.trim().ifBlank { chapters.firstOrNull()?.title ?: state.selectedSubject }
                        onExplainTopic(q)
                    },
                    enabled = !state.isGeneratingStudyContent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_explain_ai_button")
                ) {
                    if (state.isGeneratingStudyContent) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generating Explanation...")
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Explain Concept with AI")
                    }
                }

                val explanation = state.aiStudyExplanation
                if (!explanation.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = explanation,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = {
                                    onSaveToNotes(
                                        "${state.selectedSubject}: ${doubtTopic.ifBlank { "AI Study Note" }}",
                                        explanation
                                    )
                                }) {
                                    Icon(Icons.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Save Note")
                                }
                                TextButton(onClick = onClearAiOutputs) {
                                    Text("Clear")
                                }
                            }
                        }
                    }
                }
            }
        }

        items(chapters, key = { it.id }) { chapter ->
            val isDone = chapter.id in state.completedChapterIds
            val isExpanded = expandedId == chapter.id
            NexoraCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onToggleChapter(chapter.id, chapter.title) }) {
                        Icon(
                            imageVector = if (isDone) Icons.Outlined.CheckCircle
                            else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = if (isDone) "Mark incomplete" else "Mark chapter complete",
                            tint = if (isDone) NexoraThemeExtras.colors.success
                            else NexoraThemeExtras.colors.textMuted
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { expandedId = if (isExpanded) null else chapter.id }
                    ) {
                        Text(
                            text = chapter.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${chapter.subject} · Class ${chapter.classLevel}" + if (isDone) " · Done" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDone) NexoraThemeExtras.colors.success
                            else NexoraThemeExtras.colors.textMuted
                        )
                    }
                    IconButton(onClick = { expandedId = if (isExpanded) null else chapter.id }) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = "Expand summary"
                        )
                    }
                }
                AnimatedVisibility(visible = isExpanded) {
                    Column(
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = chapter.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                        chapter.keyPoints.forEach { pt ->
                            Text(
                                text = "• $pt",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(
                            onClick = {
                                doubtTopic = chapter.title
                                onExplainTopic(chapter.title)
                            },
                            enabled = !state.isGeneratingStudyContent
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Deep-dive with AI Tutor")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizTab(
    state: NexoraUiState,
    onGenerateAiQuiz: (String) -> Unit,
    onClearAiOutputs: () -> Unit
) {
    val starterQuestions = remember(state.selectedClassLevel, state.selectedSubject) {
        StudyCurriculum.quizFor(state.selectedClassLevel, state.selectedSubject)
    }
    val questions = if (state.aiStudyQuiz.isNotEmpty()) state.aiStudyQuiz else starterQuestions
    var quizTopic by remember { mutableStateOf("") }
    var index by remember(questions) { mutableIntStateOf(0) }
    var selectedOption by remember(questions, index) { mutableStateOf<Int?>(null) }
    var showHint by remember(questions, index) { mutableStateOf(false) }
    var score by remember(questions) { mutableIntStateOf(0) }
    var finished by remember(questions) { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NexoraCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("AI Quiz Generator", style = MaterialTheme.typography.titleSmall)
                    if (state.aiStudyQuiz.isNotEmpty()) {
                        TextButton(onClick = onClearAiOutputs) { Text("Use Starter Deck") }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quizTopic,
                        onValueChange = { quizTopic = it },
                        placeholder = { Text("Topic (or leave blank)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onGenerateAiQuiz(quizTopic) },
                        enabled = !state.isGeneratingStudyContent,
                        modifier = Modifier.testTag("study_generate_quiz_button")
                    ) {
                        if (state.isGeneratingStudyContent) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Quiz")
                        }
                    }
                }
            }
        }

        if (finished) {
            item {
                NexoraCard {
                    Text("Quiz Complete", style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Score: $score / ${questions.size}",
                        style = MaterialTheme.typography.titleLarge,
                        color = NexoraThemeExtras.colors.accentBlue
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(onClick = {
                        index = 0
                        score = 0
                        selectedOption = null
                        showHint = false
                        finished = false
                    }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Retry Quiz")
                    }
                }
            }
        } else if (questions.isNotEmpty()) {
            val q = questions[index.coerceIn(0, questions.lastIndex)]
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Question ${index + 1} of ${questions.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = NexoraThemeExtras.colors.textSecondary
                    )
                    StatusPill(
                        label = (if (state.aiStudyQuiz.isNotEmpty()) "AI QUIZ · " else "") + "SCORE: $score",
                        dotColor = NexoraThemeExtras.colors.accentBlue
                    )
                }
            }
            item {
                NexoraCard {
                    Text(
                        text = "${q.subject} · Class ${q.classLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexoraThemeExtras.colors.accentViolet
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(q.question, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    q.options.forEachIndexed { optIdx, opt ->
                        val isPicked = selectedOption == optIdx
                        val isCorrect = optIdx == q.correctIndex
                        val borderColor = when {
                            selectedOption == null -> NexoraThemeExtras.colors.cardBorder
                            isCorrect -> NexoraThemeExtras.colors.success
                            isPicked -> NexoraThemeExtras.colors.danger
                            else -> NexoraThemeExtras.colors.cardBorderSubtle
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = selectedOption == null) {
                                    selectedOption = optIdx
                                    if (optIdx == q.correctIndex) score++
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.2.dp, borderColor)
                        ) {
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    if (selectedOption == null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = { showHint = !showHint }) {
                            Icon(
                                Icons.Outlined.Lightbulb,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = NexoraThemeExtras.colors.warning
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (showHint) "Hide Hint" else "Show Hint", color = NexoraThemeExtras.colors.warning)
                        }
                        AnimatedVisibility(visible = showHint) {
                            Text(
                                text = "Hint: ${q.hint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = NexoraThemeExtras.colors.warning,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.height(10.dp))
                        val correct = selectedOption == q.correctIndex
                        Text(
                            text = if (correct) "Correct!" else "Not quite — explanation:",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (correct) NexoraThemeExtras.colors.success else NexoraThemeExtras.colors.danger
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = q.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = {
                            if (index + 1 < questions.size) {
                                index++
                                selectedOption = null
                                showHint = false
                            } else {
                                finished = true
                            }
                        }) {
                            Text(if (index + 1 < questions.size) "Next Question" else "See Score")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardsTab(
    state: NexoraUiState,
    onGenerateAiFlashcards: (String) -> Unit,
    onClearAiOutputs: () -> Unit
) {
    val starterCards = remember(state.selectedClassLevel, state.selectedSubject) {
        StudyCurriculum.flashcardsFor(state.selectedClassLevel, state.selectedSubject)
    }
    val cards = if (state.aiStudyFlashcards.isNotEmpty()) state.aiStudyFlashcards else starterCards
    var cardsTopic by remember { mutableStateOf("") }
    var index by remember(cards) { mutableIntStateOf(0) }
    var flipped by remember(cards, index) { mutableStateOf(false) }
    val card = cards[index % cards.size]

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            NexoraCard(contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("AI Flashcard Deck", style = MaterialTheme.typography.titleSmall)
                    if (state.aiStudyFlashcards.isNotEmpty()) {
                        TextButton(onClick = onClearAiOutputs) { Text("Use Starter") }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = cardsTopic,
                        onValueChange = { cardsTopic = it },
                        placeholder = { Text("Chapter or topic") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onGenerateAiFlashcards(cardsTopic) },
                        enabled = !state.isGeneratingStudyContent,
                        modifier = Modifier.testTag("study_generate_cards_button")
                    ) {
                        if (state.isGeneratingStudyContent) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Cards")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Card ${(index % cards.size) + 1} of ${cards.size}", style = MaterialTheme.typography.labelLarge)
                StatusPill(
                    label = (if (state.aiStudyFlashcards.isNotEmpty()) "AI · " else "") + card.subject.uppercase(),
                    dotColor = NexoraThemeExtras.colors.accentCyan
                )
            }
        }

        item {
            NexoraCard(
                onClick = { flipped = !flipped },
                borderColor = if (flipped) NexoraThemeExtras.colors.accentViolet else NexoraThemeExtras.colors.accentBlue,
                contentPadding = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Style,
                        contentDescription = null,
                        tint = if (flipped) NexoraThemeExtras.colors.accentViolet else NexoraThemeExtras.colors.accentBlue,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (flipped) card.back else card.front,
                        style = if (flipped) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.headlineMedium,
                        fontWeight = if (flipped) FontWeight.Normal else FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (flipped) "Tap to show concept" else "Tap to flip for answer",
                        style = MaterialTheme.typography.labelSmall,
                        color = NexoraThemeExtras.colors.textMuted
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = { index = (index - 1 + cards.size) % cards.size },
                    modifier = Modifier.weight(1f)
                ) { Text("Previous") }
                Button(
                    onClick = { index = (index + 1) % cards.size },
                    modifier = Modifier.weight(1f)
                ) { Text("Next Card") }
            }
        }
    }
}

@Composable
private fun TimetableTab(
    state: NexoraUiState,
    onOpenAdd: () -> Unit,
    onDelete: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Weekly Timetable",
                subtitle = "Saved to your workspace",
                actionLabel = "+ Add slot",
                onAction = onOpenAdd
            )
        }
        items(state.timetableSlots, key = { it.id }) { slot ->
            NexoraCard(contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = NexoraThemeExtras.colors.accentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${slot.day} · ${slot.subject}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${slot.time}" + if (slot.focus.isNotBlank()) " · ${slot.focus}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = NexoraThemeExtras.colors.textSecondary
                        )
                    }
                    IconButton(onClick = { onDelete(slot.id) }) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete slot",
                            tint = NexoraThemeExtras.colors.textMuted
                        )
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onOpenAdd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Revision Session")
            }
        }
    }
}

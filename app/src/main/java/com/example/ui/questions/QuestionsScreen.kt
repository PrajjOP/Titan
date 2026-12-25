package com.example.ui.questions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.JeeQuestion
import com.example.data.MistakeType
import com.example.data.QuestionStatus
import com.example.data.Subject
import com.example.data.UiState
import com.example.ui.components.DifficultyChip
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatRelativeDate
import com.example.ui.components.subjectIcon
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.subjectAccent

@Composable
fun QuestionsScreen(
    questionsState: UiState<List<JeeQuestion>>,
    selectedSubject: Subject,
    searchQuery: String,
    onSubjectSelected: (Subject) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddQuestion: (Subject) -> Unit,
    onOpenQuestion: (JeeQuestion) -> Unit,
    onCycleStatus: (JeeQuestion) -> Unit,
    onToggleBookmark: (JeeQuestion) -> Unit,
    onDeleteQuestion: (JeeQuestion) -> Unit,
    onAskVoiceTutor: (Subject, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showSearch by remember { mutableStateOf(false) }
    var statusFilter by remember { mutableStateOf<QuestionStatus?>(null) }
    var bookmarkedOnly by remember { mutableStateOf(false) }

    val allQuestions = (questionsState as? UiState.Success)?.data.orEmpty()
    val subjectQuestions = remember(allQuestions, selectedSubject) {
        allQuestions.filter { it.subjectEnum == selectedSubject }
    }
    val filteredQuestions = remember(subjectQuestions, statusFilter, bookmarkedOnly, searchQuery) {
        subjectQuestions.filter { q ->
            val matchesStatus = statusFilter == null || q.statusEnum == statusFilter
            val matchesBookmark = !bookmarkedOnly || q.bookmarked
            val term = searchQuery.trim().lowercase()
            val matchesSearch = term.isEmpty() ||
                q.title.lowercase().contains(term) ||
                q.chapter.lowercase().contains(term) ||
                q.prompt.lowercase().contains(term)
            matchesStatus && matchesBookmark && matchesSearch
        }
    }

    val accent = subjectAccent(selectedSubject)
    val solvedCount = subjectQuestions.count { it.statusEnum == QuestionStatus.SOLVED }
    val revisionCount = subjectQuestions.count { it.statusEnum == QuestionStatus.NEEDS_REVISION }
    val avgMins = if (subjectQuestions.isEmpty()) 0L else {
        subjectQuestions.map { it.timeMinutes }.average().toLong()
    }
    val masteryFraction = if (subjectQuestions.isEmpty()) 0f else {
        solvedCount.toFloat() / subjectQuestions.size.toFloat()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "JEE Question Log",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Separate records for Maths, Physics & Chemistry",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) onSearchQueryChange("")
                    }
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search questions"
                    )
                }
            }

            // Strictly Separated Maths / Physics / Chemistry Tab Bar
            val subjects = Subject.jeeSubjects
            val selectedIndex = subjects.indexOf(selectedSubject).coerceAtLeast(0)
            TabRow(
                selectedTabIndex = selectedIndex,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = accent.primary,
                indicator = { tabPositions ->
                    if (selectedIndex < tabPositions.size) {
                        SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedIndex]),
                            height = 3.dp,
                            color = accent.primary
                        )
                    }
                }
            ) {
                subjects.forEach { subj ->
                    val count = allQuestions.count { it.subjectEnum == subj }
                    val subjAccent = subjectAccent(subj)
                    val selected = subj == selectedSubject
                    Tab(
                        selected = selected,
                        onClick = { onSubjectSelected(subj) },
                        modifier = Modifier.testTag("question_tab_${subj.name.lowercase()}"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = subjectIcon(subj),
                                    contentDescription = null,
                                    tint = if (selected) subjAccent.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = subj.label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) subjAccent.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    color = if (selected) subjAccent.container else MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) subjAccent.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    )
                }
            }

            AnimatedVisibility(visible = showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search chapter, question, formula…") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Subject Progress Card
                item {
                    Surface(
                        color = accent.container.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${selectedSubject.label} Mastery",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = accent.onContainer
                                )
                                Text(
                                    text = "$solvedCount / ${subjectQuestions.size} solved (${(masteryFraction * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent.onContainer
                                )
                            }
                            LinearProgressIndicator(
                                progress = { masteryFraction },
                                color = accent.primary,
                                trackColor = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Needs revision: $revisionCount",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accent.onContainer
                                )
                                Text(
                                    text = "Avg time: ${avgMins}m / Q",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent.onContainer
                                )
                            }
                        }
                    }
                }

                // Filter Row
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = statusFilter == null && !bookmarkedOnly,
                            onClick = { statusFilter = null; bookmarkedOnly = false },
                            label = { Text("All") }
                        )
                        QuestionStatus.entries.forEach { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = if (statusFilter == st) null else st },
                                label = { Text(st.label) }
                            )
                        }
                        FilterChip(
                            selected = bookmarkedOnly,
                            onClick = { bookmarkedOnly = !bookmarkedOnly },
                            label = { Text("Bookmarked") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Bookmark,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }

                when (questionsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = accent.primary)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Quiz,
                                title = "Failed to load questions",
                                subtitle = questionsState.message,
                                accentColor = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (filteredQuestions.isEmpty()) {
                            item {
                                EmptyStatePanel(
                                    icon = subjectIcon(selectedSubject),
                                    title = "No ${selectedSubject.label} questions yet",
                                    subtitle = "Log PYQs, mock problems, mistake types, time taken, and link your rough-work sketches.",
                                    accentColor = accent.primary,
                                    actionLabel = "Log ${selectedSubject.label} Question",
                                    onAction = { onAddQuestion(selectedSubject) }
                                )
                            }
                        } else {
                            items(filteredQuestions, key = { it.id }) { q ->
                                QuestionCard(
                                    question = q,
                                    onClick = { onOpenQuestion(q) },
                                    onCycleStatus = { onCycleStatus(q) },
                                    onToggleBookmark = { onToggleBookmark(q) },
                                    onDelete = { onDeleteQuestion(q) },
                                    onAskTutor = {
                                        onAskVoiceTutor(
                                            q.subjectEnum,
                                            "Walk me through this JEE ${q.subjectEnum.label} question from ${q.chapter}: ${q.title}. ${q.prompt.take(350)}"
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { onAddQuestion(selectedSubject) },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Log ${selectedSubject.label}") },
            containerColor = accent.primary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_question_fab")
        )
    }
}

@Composable
private fun QuestionCard(
    question: JeeQuestion,
    onClick: () -> Unit,
    onCycleStatus: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDelete: () -> Unit,
    onAskTutor: () -> Unit
) {
    val accent = subjectAccent(question.subjectEnum)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("question_card_${question.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = accent.container,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = question.chapter,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent.onContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = question.sourceEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            imageVector = if (question.bookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark question",
                            tint = if (question.bookmarked) WarmAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onAskTutor) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Ask AI Voice Tutor",
                            tint = accent.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete question",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Text(
                text = question.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (question.prompt.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = question.prompt.replace("\n", " "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onCycleStatus() }
                    ) {
                        StatusBadge(question.statusEnum)
                    }
                    DifficultyChip(question.difficultyEnum)
                    if (!question.sketchFileId.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Brush,
                                contentDescription = "Has sketch",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 5.dp, vertical = 3.dp)
                                    .size(12.dp)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (question.timeMinutes > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "${question.timeMinutes}m",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = formatRelativeDate(question.updatedAt ?: question.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (question.mistakeTypeEnum != MistakeType.NONE) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Mistake tag: ${question.mistakeTypeEnum.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

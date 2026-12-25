package com.example.ui.questions

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Difficulty
import com.example.data.JeeQuestion
import com.example.data.MistakeType
import com.example.data.QuestionSource
import com.example.data.QuestionStatus
import com.example.data.SketchStorage
import com.example.data.Subject
import com.example.ui.components.MathSymbolBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.subjectAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionEditorScreen(
    initialQuestion: JeeQuestion,
    userId: String,
    sketchStorage: SketchStorage,
    onBack: () -> Unit,
    onSave: (JeeQuestion) -> Unit,
    onDelete: (String) -> Unit,
    onOpenInDrawTab: (JeeQuestion) -> Unit,
    onAskVoiceTutor: (Subject, String) -> Unit
) {
    BackHandler { onBack() }

    var subject by remember(initialQuestion.id) { mutableStateOf(initialQuestion.subjectEnum) }
    var chapter by remember(initialQuestion.id) { mutableStateOf(initialQuestion.chapter) }
    var title by remember(initialQuestion.id) { mutableStateOf(initialQuestion.title) }
    var prompt by remember(initialQuestion.id) { mutableStateOf(initialQuestion.prompt) }
    var source by remember(initialQuestion.id) { mutableStateOf(initialQuestion.sourceEnum) }
    var difficulty by remember(initialQuestion.id) { mutableStateOf(initialQuestion.difficultyEnum) }
    var status by remember(initialQuestion.id) { mutableStateOf(initialQuestion.statusEnum) }
    var mistakeType by remember(initialQuestion.id) { mutableStateOf(initialQuestion.mistakeTypeEnum) }
    var timeMinutes by remember(initialQuestion.id) { mutableLongStateOf(initialQuestion.timeMinutes) }
    var solutionNotes by remember(initialQuestion.id) { mutableStateOf(initialQuestion.solutionNotes) }
    var bookmarked by remember(initialQuestion.id) { mutableStateOf(initialQuestion.bookmarked) }
    var showError by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var attachedBitmap by remember(initialQuestion.sketchFileId) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(initialQuestion.sketchFileId) {
        val f = initialQuestion.sketchFileId
        attachedBitmap = if (!f.isNullOrBlank()) sketchStorage.loadSketchBitmap(userId, f) else null
    }

    fun buildQuestion(): JeeQuestion = initialQuestion.copy(
        subject = subject.name,
        chapter = chapter.trim(),
        title = title.trim(),
        prompt = prompt,
        source = source.name,
        difficulty = difficulty.name,
        status = status.name,
        mistakeType = mistakeType.name,
        timeMinutes = timeMinutes.coerceIn(0L, 300L),
        solutionNotes = solutionNotes,
        bookmarked = bookmarked
    )

    Scaffold(
        modifier = Modifier.safeDrawingPadding(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("question_editor_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        if (initialQuestion.id.isBlank()) "Log JEE Question" else "Edit Question",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    IconButton(onClick = { bookmarked = !bookmarked }) {
                        Icon(
                            if (bookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Bookmark question",
                            tint = if (bookmarked) WarmAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (initialQuestion.id.isNotBlank()) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete question",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (title.isBlank() || chapter.isBlank()) showError = true else onSave(buildQuestion())
                        },
                        modifier = Modifier.testTag("question_save_button")
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Save question",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Subject", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Subject.jeeSubjects.forEach { s ->
                    val accent = subjectAccent(s)
                    FilterChip(
                        selected = subject == s,
                        onClick = { subject = s },
                        label = { Text(s.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.container,
                            selectedLabelColor = accent.onContainer
                        ),
                        modifier = Modifier.testTag("q_subject_${s.name.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (it.isNotBlank() && chapter.isNotBlank()) showError = false
                },
                label = { Text("Question Label *") },
                placeholder = { Text("e.g., JEE Adv 2023 Q4 — Torque Equilibrium") },
                isError = showError && title.isBlank(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("question_title_input")
            )

            OutlinedTextField(
                value = chapter,
                onValueChange = {
                    chapter = it
                    if (it.isNotBlank() && title.isNotBlank()) showError = false
                },
                label = { Text("Chapter *") },
                placeholder = { Text("e.g., Definite Integration, Thermodynamics") },
                isError = showError && chapter.isBlank(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("question_chapter_input")
            )

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Question Statement / Summary") },
                minLines = 3,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Status", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuestionStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.label) }
                    )
                }
            }

            Text("Difficulty & Source", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Difficulty.entries.forEach { d ->
                    FilterChip(
                        selected = difficulty == d,
                        onClick = { difficulty = d },
                        label = { Text(d.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuestionSource.entries.forEach { src ->
                    FilterChip(
                        selected = source == src,
                        onClick = { source = src },
                        label = { Text(src.label) }
                    )
                }
            }

            // Time taken stepper (accessible 48dp IconButtons!)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Time Taken (minutes)", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (timeMinutes > 0) timeMinutes-- }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease time")
                        }
                        Text(
                            text = "${timeMinutes}m",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(onClick = { if (timeMinutes < 300) timeMinutes++ }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase time")
                        }
                    }
                }
            }

            Text("Mistake Analysis", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MistakeType.entries.forEach { m ->
                    FilterChip(
                        selected = mistakeType == m,
                        onClick = { mistakeType = m },
                        label = { Text(m.label) }
                    )
                }
            }

            MathSymbolBar(onInsertSymbol = { sym -> solutionNotes += sym })

            OutlinedTextField(
                value = solutionNotes,
                onValueChange = { solutionNotes = it },
                label = { Text("Solution Approach & Key Takeaway") },
                placeholder = { Text("Record final answer, shortcut method, or concept trap…") },
                minLines = 4,
                maxLines = 14,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("question_solution_input")
            )

            if (attachedBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Linked Rough Work / Annotation", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        Image(
                            bitmap = attachedBitmap!!.asImageBitmap(),
                            contentDescription = "Linked question sketch",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (title.isBlank() || chapter.isBlank()) showError = true else onOpenInDrawTab(buildQuestion())
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Solve on Canvas")
                }
                OutlinedButton(
                    onClick = {
                        onAskVoiceTutor(
                            subject,
                            "Help me solve this ${subject.label} question (${chapter.ifBlank { "JEE" }}): $title. $prompt"
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Tutor")
                }
            }

            Button(
                onClick = {
                    if (title.isBlank() || chapter.isBlank()) showError = true else onSave(buildQuestion())
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("question_submit_button")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Question Record")
            }

            Spacer(Modifier.height(20.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this question log?") },
            text = { Text("This question record will be removed from your account.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(initialQuestion.id)
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

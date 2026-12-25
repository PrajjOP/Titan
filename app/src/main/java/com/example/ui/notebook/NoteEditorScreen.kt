package com.example.ui.notebook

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
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import com.example.data.PaperStyle
import com.example.data.SketchStorage
import com.example.data.StudyNote
import com.example.data.Subject
import com.example.ui.components.MathSymbolBar
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.subjectAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    initialNote: StudyNote,
    userId: String,
    sketchStorage: SketchStorage,
    onBack: () -> Unit,
    onSave: (StudyNote) -> Unit,
    onDelete: (String) -> Unit,
    onOpenInDrawTab: (StudyNote) -> Unit,
    onAskVoiceTutor: (Subject, String) -> Unit
) {
    BackHandler { onBack() }

    var title by remember(initialNote.id) { mutableStateOf(initialNote.title) }
    var chapter by remember(initialNote.id) { mutableStateOf(initialNote.chapter) }
    var content by remember(initialNote.id) { mutableStateOf(initialNote.content) }
    var subject by remember(initialNote.id) { mutableStateOf(initialNote.subjectEnum) }
    var paperStyle by remember(initialNote.id) { mutableStateOf(initialNote.paperStyleEnum) }
    var tagsText by remember(initialNote.id) { mutableStateOf(initialNote.tags.joinToString(", ")) }
    var pinned by remember(initialNote.id) { mutableStateOf(initialNote.pinned) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }

    var attachedBitmap by remember(initialNote.sketchFileId) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(initialNote.sketchFileId) {
        val file = initialNote.sketchFileId
        attachedBitmap = if (!file.isNullOrBlank()) {
            sketchStorage.loadSketchBitmap(userId, file)
        } else null
    }

    fun buildNote(): StudyNote = initialNote.copy(
        title = title.trim(),
        chapter = chapter.trim(),
        content = content,
        subject = subject.name,
        paperStyle = paperStyle.name,
        tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10),
        pinned = pinned
    )

    Scaffold(
        modifier = Modifier.safeDrawingPadding(),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("note_editor_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        if (initialNote.id.isBlank()) "New Study Note" else "Edit Note",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    IconButton(onClick = { pinned = !pinned }) {
                        Icon(
                            imageVector = if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin note",
                            tint = if (pinned) WarmAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (initialNote.id.isNotBlank()) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete note",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (title.isBlank()) {
                                titleError = true
                            } else {
                                onSave(buildNote())
                            }
                        },
                        modifier = Modifier.testTag("note_save_button")
                    ) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Save note",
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
            // Subject selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Subject.entries.forEach { s ->
                    val accent = subjectAccent(s)
                    FilterChip(
                        selected = subject == s,
                        onClick = { subject = s },
                        label = { Text(s.label) },
                        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.container,
                            selectedLabelColor = accent.onContainer
                        )
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (it.isNotBlank()) titleError = false
                },
                label = { Text("Note Title") },
                placeholder = { Text("e.g., Electrostatics Gauss Law Tricks") },
                isError = titleError,
                supportingText = if (titleError) { { Text("Please enter a title") } } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = chapter,
                    onValueChange = { chapter = it },
                    label = { Text("Chapter") },
                    placeholder = { Text("Optics, Calculus…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("Tags") },
                    placeholder = { Text("pyq, formula") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            // Quick JEE Math / Physics / Chemistry Symbol Insert Bar
            MathSymbolBar(onInsertSymbol = { sym -> content += sym })

            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Notes & Derivations") },
                placeholder = { Text("Write formulas, key insights, exceptions, reaction mechanisms…") },
                minLines = 7,
                maxLines = 20,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_content_input")
            )

            // Paper style selector for attached sketch
            Text(
                text = "Paper Template",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaperStyle.entries.forEach { p ->
                    FilterChip(
                        selected = paperStyle == p,
                        onClick = { paperStyle = p },
                        label = { Text(p.label) }
                    )
                }
            }

            // Attached sketch preview if available
            if (attachedBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Attached Sketch / Annotation",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Image(
                            bitmap = attachedBitmap!!.asImageBitmap(),
                            contentDescription = "Attached sketch preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }

            // Quick bridge actions to Draw tab & Live Voice Tutor
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (title.isBlank()) {
                            titleError = true
                        } else {
                            onOpenInDrawTab(buildNote())
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("note_open_draw_button")
                ) {
                    Icon(Icons.Rounded.Brush, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sketch / Annotate")
                }
                OutlinedButton(
                    onClick = {
                        onAskVoiceTutor(
                            subject,
                            "Help me understand this ${subject.label} note titled '${title.ifBlank { chapter }}': ${content.take(400)}"
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("note_ask_tutor_button")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Tutor")
                }
            }

            Button(
                onClick = {
                    if (title.isBlank()) titleError = true else onSave(buildNote())
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Note to Cloud")
            }

            Spacer(Modifier.height(20.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this note?") },
            text = { Text("This note will be permanently removed from your account.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(initialNote.id)
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

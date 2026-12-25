package com.example.ui.tutor

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SketchStorage
import com.example.data.Subject
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.ChemistryEmerald
import com.example.ui.theme.MathsBlue
import com.example.ui.theme.PhysicsTeal
import com.example.ui.theme.RevisionCrimson
import com.example.ui.theme.subjectAccent
import kotlinx.coroutines.launch

@Composable
fun AiTutorScreen(
    tutorViewModel: AiTutorViewModel,
    sketchStorage: SketchStorage,
    pendingSubject: Subject,
    consumePendingPrompt: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val liveState by tutorViewModel.liveState.collectAsStateWithLifecycle()
    val liveError by tutorViewModel.liveError.collectAsStateWithLifecycle()
    val selectedSubject by tutorViewModel.selectedSubject.collectAsStateWithLifecycle()
    val selectedVoice by tutorViewModel.selectedVoice.collectAsStateWithLifecycle()
    val liveLog by tutorViewModel.liveLog.collectAsStateWithLifecycle()
    val solverState by tutorViewModel.solverState.collectAsStateWithLifecycle()

    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Live Voice, 1 = Doubt Solver
    var textPrompt by remember { mutableStateOf("") }
    var liveHintInput by remember { mutableStateOf("") }
    var attachedDoubtImage by remember { mutableStateOf<Bitmap?>(null) }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    LaunchedEffect(pendingSubject) {
        if (pendingSubject != Subject.GENERAL) {
            tutorViewModel.setSubject(pendingSubject)
        }
        val prompt = consumePendingPrompt()
        if (prompt.isNotBlank()) {
            textPrompt = prompt
            liveHintInput = prompt
        }
    }

    // Stop active voice session when leaving the tab
    DisposableEffect(Unit) {
        onDispose {
            if (tutorViewModel.liveState.value == LiveVoiceState.LIVE) {
                tutorViewModel.stopLiveConversation()
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            tutorViewModel.startLiveConversation(liveHintInput)
            liveHintInput = ""
        } else {
            permissionDeniedNote = true
        }
    }

    val doubtPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                sketchStorage.decodePhotoUri(uri, maxDimension = 1280).onSuccess { bmp ->
                    attachedDoubtImage = bmp
                }
            }
        }
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_tutor_banner_1798209845895)
    } else null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "AI JEE Tutor",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Real-time voice tutoring & step-by-step doubt solving",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = modeIndex == 0,
                onClick = { modeIndex = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                icon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tutor_mode_voice")
            ) {
                Text("Live Voice")
            }
            SegmentedButton(
                selected = modeIndex == 1,
                onClick = { modeIndex = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tutor_mode_solver")
            ) {
                Text("Text & Photo")
            }
        }

        Spacer(Modifier.height(10.dp))

        // Subject Focus Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(Subject.GENERAL, Subject.MATHS, Subject.PHYSICS, Subject.CHEMISTRY).forEach { s ->
                val accent = subjectAccent(s)
                FilterChip(
                    selected = selectedSubject == s,
                    onClick = { tutorViewModel.setSubject(s) },
                    label = { Text(if (s == Subject.GENERAL) "All JEE" else s.label) },
                    colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accent.container,
                        selectedLabelColor = accent.onContainer
                    )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (modeIndex == 0) {
            // --- LIVE VOICE MODE (gemini-4-live) ---
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Hero Acoustic Orb Visualizer Card
                Card(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        AsyncImage(
                            model = R.drawable.img_tutor_banner_1798209845895,
                            contentDescription = "Gemini Live Voice Tutor backdrop",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(BlueprintNavy.copy(alpha = 0.48f))
                        )
                        LiveVoiceOrb(
                            state = liveState,
                            modifier = Modifier
                                .size(132.dp)
                                .align(Alignment.Center)
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp)
                        ) {
                            Text(
                                text = when (liveState) {
                                    LiveVoiceState.IDLE -> "Ready · Gemini Live"
                                    LiveVoiceState.CONNECTING -> "Connecting voice stream…"
                                    LiveVoiceState.LIVE -> "Live · Speak naturally"
                                    LiveVoiceState.ERROR -> "Connection interrupted"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Voice Picker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Voice:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf("Puck", "Aoede", "Charon", "Fenrir", "Kore").forEach { voice ->
                        FilterChip(
                            selected = selectedVoice == voice,
                            onClick = { tutorViewModel.setVoice(voice) },
                            enabled = liveState == LiveVoiceState.IDLE || liveState == LiveVoiceState.ERROR,
                            label = { Text(voice) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Optional context hint sent when voice session begins (or during live chat)
                OutlinedTextField(
                    value = liveHintInput,
                    onValueChange = { liveHintInput = it },
                    placeholder = { Text("Optional topic or question context…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        if (liveState == LiveVoiceState.LIVE && liveHintInput.isNotBlank()) {
                            IconButton(onClick = {
                                tutorViewModel.sendLiveTextHint(liveHintInput)
                                liveHintInput = ""
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send context")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))

                // Primary Live Voice Control Button
                if (liveState == LiveVoiceState.LIVE) {
                    Button(
                        onClick = { tutorViewModel.stopLiveConversation() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RevisionCrimson,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("stop_live_voice_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null)
                        Spacer(Modifier.width(10.dp))
                        Text("End Live Conversation", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    Button(
                        onClick = {
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPermission) {
                                permissionDeniedNote = false
                                tutorViewModel.startLiveConversation(liveHintInput)
                                liveHintInput = ""
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        enabled = liveState != LiveVoiceState.CONNECTING,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .testTag("start_live_voice_button")
                    ) {
                        if (liveState == LiveVoiceState.CONNECTING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Connecting…")
                        } else {
                            Icon(Icons.Rounded.Mic, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            Text("Start Voice Conversation", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                AnimatedVisibility(visible = permissionDeniedNote) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.MicOff, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = stringResource(R.string.mic_permission_rationale),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = liveError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Text(
                            text = liveError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (liveLog.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Session Activity",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(Modifier.height(8.dp))
                    liveLog.forEach { entry ->
                        Surface(
                            color = if (entry.fromUser) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = entry.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (entry.fromUser) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        } else {
            // --- WRITTEN / PHOTO DOUBT SOLVER (gemini-4-hydrogen + gemini-3.5-flash-lite failover) ---
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = textPrompt,
                    onValueChange = { textPrompt = it },
                    label = { Text("Ask a JEE Doubt") },
                    placeholder = { Text("Paste a question or attach a photo of your problem…") },
                    minLines = 3,
                    maxLines = 7,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("doubt_prompt_input")
                )

                if (attachedDoubtImage != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = attachedDoubtImage!!.asImageBitmap(),
                            contentDescription = "Attached question photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        IconButton(
                            onClick = { attachedDoubtImage = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = Color.White)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            doubtPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Photo")
                    }
                    Button(
                        onClick = { tutorViewModel.solveDoubtStream(textPrompt, attachedDoubtImage) },
                        enabled = solverState !is DoubtSolverUiState.Loading &&
                            (textPrompt.isNotBlank() || attachedDoubtImage != null),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("solve_doubt_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Solve Step-by-Step")
                    }
                }

                when (val s = solverState) {
                    is DoubtSolverUiState.Idle -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Try asking:\n• \"Derive the electric field on the axis of a uniformly charged ring\"\n• \"Explain King's property in definite integration with an example\"\n• \"Compare SN1 vs SN2 reactivity for JEE Organic\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    is DoubtSolverUiState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text("Thinking through your ${selectedSubject.label} problem…")
                        }
                    }
                    is DoubtSolverUiState.Streaming -> {
                        AnswerCard(text = s.text, isStreaming = true)
                    }
                    is DoubtSolverUiState.Success -> {
                        AnswerCard(text = s.text, isStreaming = false)
                    }
                    is DoubtSolverUiState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = s.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun LiveVoiceOrb(state: LiveVoiceState, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "voice_orb")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = if (state == LiveVoiceState.LIVE) 1.25f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (state == LiveVoiceState.LIVE) 950 else 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val orbColor = when (state) {
        LiveVoiceState.IDLE -> PhysicsTeal
        LiveVoiceState.CONNECTING -> MathsBlue
        LiveVoiceState.LIVE -> ChemistryEmerald
        LiveVoiceState.ERROR -> RevisionCrimson
    }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.28f
            drawCircle(
                color = orbColor.copy(alpha = 0.22f),
                radius = baseRadius * pulse * 1.45f,
                center = center,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = orbColor.copy(alpha = 0.35f),
                radius = baseRadius * pulse * 1.18f,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.9f), orbColor),
                    center = center,
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = center
            )
        }
        Icon(
            imageVector = if (state == LiveVoiceState.LIVE) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
            contentDescription = null,
            tint = BlueprintNavy,
            modifier = Modifier.size(30.dp)
        )
    }
}

@Composable
private fun AnswerCard(text: String, isStreaming: Boolean) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (isStreaming) "Solving…" else "Step-by-Step Solution",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

package com.example.ui.draw

import android.graphics.Bitmap
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.JeeQuestion
import com.example.data.MediaType
import com.example.data.PaperStyle
import com.example.data.PdfDocumentHandle
import com.example.data.SketchRecord
import com.example.data.SketchStorage
import com.example.data.StudyNote
import com.example.data.Subject
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawingScreen(
    userId: String,
    sketchStorage: SketchStorage,
    savedSketches: List<SketchRecord>,
    pendingTargetNote: StudyNote?,
    pendingTargetQuestion: JeeQuestion?,
    onClearPendingTarget: () -> Unit,
    onSaveSketch: (
        bitmap: Bitmap,
        title: String,
        subject: Subject,
        paperStyle: PaperStyle,
        hasBackgroundMedia: Boolean,
        mediaType: MediaType,
        strokeCount: Long
    ) -> Unit,
    onDeleteSketch: (SketchRecord) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()

    // Drawing state
    var activeTool by remember { mutableStateOf(DrawTool.PEN) }
    var activeShape by remember { mutableStateOf(ShapeType.ARROW) }
    var selectedColor by remember { mutableStateOf(SketchPalette.presetColors[2].second) } // Cobalt
    var strokeWidth by remember { mutableFloatStateOf(5f) }
    var paperStyle by remember { mutableStateOf(PaperStyle.GRAPH) }

    // Per-page element stacks so PDF annotations persist when turning pages!
    val pageElements = remember { mutableStateMapOf<Int, List<DrawElement>>() }
    val redoStacks = remember { mutableStateMapOf<Int, List<DrawElement>>() }
    var activeElement by remember { mutableStateOf<DrawElement?>(null) }
    var elementIdCounter by remember { mutableLongStateOf(1L) }

    // Zoom & pan state
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1440)) }

    // Background annotation media (Photo or PDF)
    var backgroundBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var mediaType by remember { mutableStateOf(MediaType.NONE) }
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pdfHandle by remember { mutableStateOf<PdfDocumentHandle?>(null) }
    var currentPageIndex by remember { mutableIntStateOf(0) }

    // UI dialogs & sheets
    var showColorDialog by remember { mutableStateOf(false) }
    var showPaperMenu by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showGallerySheet by remember { mutableStateOf(false) }
    var showUploadMenu by remember { mutableStateOf(false) }
    var showStyleControls by remember { mutableStateOf(true) }

    val currentElements = pageElements[currentPageIndex].orEmpty()
    val currentRedo = redoStacks[currentPageIndex].orEmpty()

    fun commitElement(el: DrawElement) {
        pageElements[currentPageIndex] = currentElements + el
        redoStacks[currentPageIndex] = emptyList()
    }

    fun undo() {
        if (currentElements.isEmpty()) return
        val last = currentElements.last()
        pageElements[currentPageIndex] = currentElements.dropLast(1)
        redoStacks[currentPageIndex] = currentRedo + last
    }

    fun redo() {
        if (currentRedo.isEmpty()) return
        val restored = currentRedo.last()
        redoStacks[currentPageIndex] = currentRedo.dropLast(1)
        pageElements[currentPageIndex] = currentElements + restored
    }

    // Photo Picker (Zero-permission per Play Policy!)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                sketchStorage.decodePhotoUri(uri).onSuccess { bmp ->
                    pdfFile = null
                    pdfHandle = null
                    currentPageIndex = 0
                    backgroundBitmap = bmp
                    mediaType = MediaType.PHOTO
                    onNotify("Photo loaded for annotation")
                }.onFailure { e ->
                    onNotify(e.localizedMessage ?: "Failed to load photo")
                }
            }
        }
    }

    // PDF Picker via Android Storage Access Framework (OpenDocument)
    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val displayName = try {
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else "Document.pdf"
                    } ?: "Document.pdf"
                } catch (_: Exception) {
                    "Document.pdf"
                }
                sketchStorage.openPdf(uri, displayName).onSuccess { (file, handle) ->
                    pdfFile = file
                    pdfHandle = handle
                    currentPageIndex = 0
                    mediaType = MediaType.PDF
                    sketchStorage.renderPdfPage(file, 0).onSuccess { bmp ->
                        backgroundBitmap = bmp
                        onNotify("PDF loaded (${handle.pageCount} pages)")
                    }.onFailure { e ->
                        onNotify(e.localizedMessage ?: "Failed to render PDF page")
                    }
                }.onFailure { e ->
                    onNotify(e.localizedMessage ?: "Could not open PDF")
                }
            }
        }
    }

    fun switchPdfPage(newIndex: Int) {
        val file = pdfFile ?: return
        val handle = pdfHandle ?: return
        val clamped = newIndex.coerceIn(0, handle.pageCount - 1)
        if (clamped == currentPageIndex) return
        currentPageIndex = clamped
        scope.launch {
            sketchStorage.renderPdfPage(file, clamped).onSuccess { bmp ->
                backgroundBitmap = bmp
                scale = 1f
                panOffset = Offset.Zero
            }.onFailure { e ->
                onNotify(e.localizedMessage ?: "Failed to render page ${clamped + 1}")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Pending attachment context banner
        AnimatedVisibility(visible = pendingTargetNote != null || pendingTargetQuestion != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = pendingTargetNote?.let { "Attaching to Note: ${it.title}" }
                            ?: pendingTargetQuestion?.let { "Attaching to Q: ${it.title}" }
                            ?: "",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearPendingTarget) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Detach target",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Top Action Bar (Upload Photo/PDF, Paper, Undo/Redo, Gallery, Save)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Upload Photo / PDF dropdown menu
                    Box {
                        IconButton(
                            onClick = { showUploadMenu = true },
                            modifier = Modifier.testTag("draw_upload_button")
                        ) {
                            Icon(
                                Icons.Rounded.UploadFile,
                                contentDescription = "Upload photo or PDF to annotate",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        DropdownMenu(
                            expanded = showUploadMenu,
                            onDismissRequest = { showUploadMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Import Photo to Annotate") },
                                leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                onClick = {
                                    showUploadMenu = false
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import PDF to Annotate") },
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showUploadMenu = false
                                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                                }
                            )
                            if (backgroundBitmap != null) {
                                DropdownMenuItem(
                                    text = { Text("Remove Background Media") },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                    onClick = {
                                        showUploadMenu = false
                                        backgroundBitmap = null
                                        pdfFile = null
                                        pdfHandle = null
                                        mediaType = MediaType.NONE
                                        currentPageIndex = 0
                                    }
                                )
                            }
                        }
                    }

                    // Paper Template Picker
                    Box {
                        IconButton(
                            onClick = { showPaperMenu = true },
                            modifier = Modifier.testTag("draw_paper_button")
                        ) {
                            Icon(Icons.Rounded.GridOn, contentDescription = "Paper template")
                        }
                        DropdownMenu(
                            expanded = showPaperMenu,
                            onDismissRequest = { showPaperMenu = false }
                        ) {
                            PaperStyle.entries.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(if (paperStyle == p) "✓ ${p.label}" else p.label) },
                                    onClick = {
                                        paperStyle = p
                                        showPaperMenu = false
                                    }
                                )
                            }
                        }
                    }

                    IconButton(onClick = { undo() }, enabled = currentElements.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = { redo() }, enabled = currentRedo.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                    }
                    IconButton(
                        onClick = {
                            pageElements[currentPageIndex] = emptyList()
                            redoStacks[currentPageIndex] = emptyList()
                            activeElement = null
                        },
                        enabled = currentElements.isNotEmpty()
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear page")
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showGallerySheet = true },
                        modifier = Modifier.testTag("draw_gallery_button")
                    ) {
                        Icon(Icons.Rounded.Collections, contentDescription = "Saved sketches")
                    }
                    IconButton(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.testTag("draw_save_button")
                    ) {
                        Icon(
                            Icons.Rounded.Save,
                            contentDescription = "Save sketch",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // PDF Multi-page bar when annotating a PDF
        val activePdf = pdfHandle
        if (activePdf != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = activePdf.fileName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { switchPdfPage(currentPageIndex - 1) },
                            enabled = currentPageIndex > 0
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous page")
                        }
                        Text(
                            text = "${currentPageIndex + 1}/${activePdf.pageCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        IconButton(
                            onClick = { switchPdfPage(currentPageIndex + 1) },
                            enabled = currentPageIndex < activePdf.pageCount - 1
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next page")
                        }
                    }
                }
            }
        }

        // Interactive Drawing / Annotation Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                .background(Color.White)
                .onSizeChanged { canvasSize = it }
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = panOffset.x,
                    translationY = panOffset.y
                )
                .pointerInput(activeTool) {
                    if (activeTool == DrawTool.PAN) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(0.8f, 4f)
                            scale = newScale
                            panOffset += pan
                        }
                    }
                }
                .pointerInput(activeTool, activeShape, selectedColor, strokeWidth, currentPageIndex) {
                    if (activeTool != DrawTool.PAN) {
                        detectDragGestures(
                            onDragStart = { startPos ->
                                when (activeTool) {
                                    DrawTool.PEN, DrawTool.HIGHLIGHTER -> {
                                        val isHl = activeTool == DrawTool.HIGHLIGHTER
                                        activeElement = DrawElement.FreehandStroke(
                                            id = elementIdCounter++,
                                            points = listOf(startPos),
                                            color = selectedColor,
                                            strokeWidth = if (isHl) strokeWidth * 3.4f else strokeWidth,
                                            alpha = if (isHl) 0.34f else 1f,
                                            isHighlighter = isHl
                                        )
                                    }
                                    DrawTool.SHAPE -> {
                                        activeElement = DrawElement.ShapeElement(
                                            id = elementIdCounter++,
                                            type = activeShape,
                                            start = startPos,
                                            end = startPos,
                                            color = selectedColor,
                                            strokeWidth = strokeWidth
                                        )
                                    }
                                    DrawTool.ERASER -> {
                                        val remaining = pageElements[currentPageIndex].orEmpty()
                                            .filterNot { it.isHitBy(startPos) }
                                        pageElements[currentPageIndex] = remaining
                                    }
                                    DrawTool.PAN -> Unit
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val pos = change.position
                                when (val current = activeElement) {
                                    is DrawElement.FreehandStroke -> {
                                        activeElement = current.copy(points = current.points + pos)
                                    }
                                    is DrawElement.ShapeElement -> {
                                        activeElement = current.copy(end = pos)
                                    }
                                    null -> {
                                        if (activeTool == DrawTool.ERASER) {
                                            val remaining = pageElements[currentPageIndex].orEmpty()
                                                .filterNot { it.isHitBy(pos) }
                                            pageElements[currentPageIndex] = remaining
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                activeElement?.let { commitElement(it) }
                                activeElement = null
                            },
                            onDragCancel = { activeElement = null }
                        )
                    }
                }
                .testTag("drawing_canvas")
        ) {
            // Paper backdrop & background photo/PDF rendered cleanly
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawPaperBackground(paperStyle)
            }
            if (backgroundBitmap != null) {
                Image(
                    bitmap = backgroundBitmap!!.asImageBitmap(),
                    contentDescription = "Annotated background media",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                currentElements.forEach { drawElementCompose(it) }
                activeElement?.let { drawElementCompose(it) }
            }

            // Reset zoom pill when zoomed in
            if (scale > 1.05f || panOffset != Offset.Zero) {
                Surface(
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clickable {
                            scale = 1f
                            panOffset = Offset.Zero
                        }
                ) {
                    Text(
                        text = "${(scale * 100).toInt()}% · Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Studio Dock: Tool strip + Shapes selector + 18 Colors + Custom Color Picker + Stroke slider
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Tool Selector Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolChip(DrawTool.PEN, Icons.Rounded.Draw, activeTool == DrawTool.PEN) {
                        activeTool = DrawTool.PEN; showStyleControls = true
                    }
                    ToolChip(DrawTool.HIGHLIGHTER, Icons.Rounded.Brush, activeTool == DrawTool.HIGHLIGHTER) {
                        activeTool = DrawTool.HIGHLIGHTER; showStyleControls = true
                    }
                    ToolChip(DrawTool.SHAPE, Icons.Rounded.Category, activeTool == DrawTool.SHAPE) {
                        activeTool = DrawTool.SHAPE; showStyleControls = true
                    }
                    ToolChip(DrawTool.ERASER, Icons.Rounded.AutoFixOff, activeTool == DrawTool.ERASER) {
                        activeTool = DrawTool.ERASER
                    }
                    ToolChip(DrawTool.PAN, Icons.Rounded.PanTool, activeTool == DrawTool.PAN) {
                        activeTool = DrawTool.PAN
                    }
                }

                // Shapes Sub-Bar (shown when Shapes tool is active!)
                AnimatedVisibility(visible = activeTool == DrawTool.SHAPE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ShapeType.entries.forEach { shape ->
                            FilterChip(
                                selected = activeShape == shape,
                                onClick = { activeShape = shape },
                                label = { Text(shape.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("shape_${shape.name.lowercase()}")
                            )
                        }
                    }
                }

                // 18-Color Rich Palette + Custom Hue Picker Button
                AnimatedVisibility(visible = showStyleControls && activeTool != DrawTool.ERASER && activeTool != DrawTool.PAN) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Custom color picker trigger
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.sweepGradient(
                                            listOf(
                                                Color.Red, Color.Yellow, Color.Green,
                                                Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                            )
                                        )
                                    )
                                    .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable { showColorDialog = true }
                                    .testTag("custom_color_picker_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Colorize,
                                    contentDescription = "Custom color",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            SketchPalette.presetColors.forEach { (name, color) ->
                                val isSelected = selectedColor == color
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(if (isSelected) 34.dp else 28.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColor = color }
                                        .testTag("color_${name.lowercase().replace(" ", "_")}")
                                )
                            }
                        }

                        // Stroke Width Control
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Size ${strokeWidth.toInt()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(52.dp)
                            )
                            Slider(
                                value = strokeWidth,
                                onValueChange = { strokeWidth = it },
                                valueRange = 2f..24f,
                                colors = SliderDefaults.colors(
                                    thumbColor = selectedColor,
                                    activeTrackColor = selectedColor
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Custom HSL Color Picker Dialog
    if (showColorDialog) {
        CustomColorPickerDialog(
            initialColor = selectedColor,
            onDismiss = { showColorDialog = false },
            onSelect = {
                selectedColor = it
                showColorDialog = false
            }
        )
    }

    // Save Sketch Dialog
    if (showSaveDialog) {
        SaveSketchDialog(
            defaultTitle = pendingTargetNote?.title?.let { "$it Sketch" }
                ?: pendingTargetQuestion?.title?.let { "$it Work" }
                ?: pdfHandle?.fileName?.substringBeforeLast(".")?.let { "$it p${currentPageIndex + 1}" }
                ?: "",
            defaultSubject = pendingTargetNote?.subjectEnum
                ?: pendingTargetQuestion?.subjectEnum
                ?: Subject.MATHS,
            isAttaching = pendingTargetNote != null || pendingTargetQuestion != null,
            onDismiss = { showSaveDialog = false },
            onSave = { title, subject ->
                showSaveDialog = false
                val exported = renderCanvasToBitmap(
                    width = canvasSize.width,
                    height = canvasSize.height,
                    paperStyle = paperStyle,
                    backgroundBitmap = backgroundBitmap,
                    elements = currentElements,
                    density = density
                )
                onSaveSketch(
                    exported,
                    title,
                    subject,
                    paperStyle,
                    backgroundBitmap != null,
                    mediaType,
                    currentElements.size.toLong()
                )
            }
        )
    }

    // Saved Sketches Library Bottom Sheet
    if (showGallerySheet) {
        ModalBottomSheet(onDismissRequest = { showGallerySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Saved Sketches & Annotations", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                if (savedSketches.isEmpty()) {
                    Text(
                        "No saved sketches yet. Draw or annotate a photo/PDF and tap Save!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(bottom = 24.dp)
                    ) {
                        items(savedSketches, key = { it.id }) { sketch ->
                            SavedSketchCard(
                                userId = userId,
                                sketch = sketch,
                                sketchStorage = sketchStorage,
                                onLoadIntoCanvas = { bmp ->
                                    backgroundBitmap = bmp
                                    mediaType = sketch.mediaTypeEnum
                                    paperStyle = sketch.paperStyleEnum
                                    showGallerySheet = false
                                    onNotify("Loaded '${sketch.title}'")
                                },
                                onDelete = { onDeleteSketch(sketch) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolChip(
    tool: DrawTool,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        label = { Text(tool.label, maxLines = 1) },
        modifier = Modifier.testTag("tool_${tool.name.lowercase()}")
    )
}

@Composable
private fun CustomColorPickerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onSelect: (Color) -> Unit
) {
    val hsv = remember {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgbCompat(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    val previewColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Sketch Color") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(previewColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                )
                Text("Hue (${hue.toInt()}°)", style = MaterialTheme.typography.labelSmall)
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text("Saturation (${(sat * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)
                Text("Brightness (${(value * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0.05f..1f)
            }
        },
        confirmButton = {
            Button(onClick = { onSelect(previewColor) }) {
                Text("Use Color")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun Color.toArgbCompat(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(),
    (red * 255).toInt(),
    (green * 255).toInt(),
    (blue * 255).toInt()
)

@Composable
private fun SaveSketchDialog(
    defaultTitle: String,
    defaultSubject: Subject,
    isAttaching: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Subject) -> Unit
) {
    var title by remember { mutableStateOf(defaultTitle) }
    var subject by remember { mutableStateOf(defaultSubject) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAttaching) "Save & Attach Sketch" else "Save to Sketch Library") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Sketch Title") },
                    placeholder = { Text("e.g., FBD Pulley System") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Subject.entries.forEach { s ->
                        FilterChip(
                            selected = subject == s,
                            onClick = { subject = s },
                            label = { Text(s.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title.trim().ifBlank { "Study Sketch" }, subject) }) {
                Text(if (isAttaching) "Save & Attach" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun SavedSketchCard(
    userId: String,
    sketch: SketchRecord,
    sketchStorage: SketchStorage,
    onLoadIntoCanvas: (Bitmap) -> Unit,
    onDelete: () -> Unit
) {
    var preview by remember(sketch.localFileName) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(sketch.localFileName) {
        preview = sketchStorage.loadSketchBitmap(userId, sketch.localFileName)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .width(164.dp)
            .clickable { preview?.let(onLoadIntoCanvas) }
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                if (preview != null) {
                    Image(
                        bitmap = preview!!.asImageBitmap(),
                        contentDescription = sketch.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sketch.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${sketch.subjectEnum.label} · ${sketch.mediaTypeEnum.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete sketch",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

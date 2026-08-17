package com.example.ui.screens.basic_editor

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.model.*
import com.example.data.repository.PhotoRepository
import com.example.ui.components.AdjustmentSlider
import com.example.ui.components.TextOverlayDialog
import com.example.ui.theme.*
import com.example.utils.BitmapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class BasicEditorTab(val title: String, val icon: ImageVector) {
    ADJUST("Adjust", Icons.Default.Tune),
    FILTERS("Filters", Icons.Default.AutoFixHigh),
    TRANSFORM("Crop/Rotate", Icons.Default.CropRotate),
    TEXT("Text", Icons.Default.TextFields),
    DOODLE("Doodle", Icons.Default.Brush)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicEditorScreen(
    presetId: String?,
    imageUri: Uri?,
    photoRepository: PhotoRepository,
    onNavigateBack: () -> Unit,
    onProjectSaved: (projectId: Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var currentAdjustments by remember { mutableStateOf(BasicEditorAdjustments()) }
    var currentPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Undo / Redo History Stack
    val history = remember { mutableStateListOf(BasicEditorAdjustments()) }
    var historyIndex by remember { mutableIntStateOf(0) }

    var selectedTab by remember { mutableStateOf(BasicEditorTab.ADJUST) }
    var showTextDialog by remember { mutableStateOf(false) }
    var editingTextItem by remember { mutableStateOf<TextOverlayItem?>(null) }

    var isSaving by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var projectTitle by remember { mutableStateOf("Basic_Edit_${System.currentTimeMillis() % 10000}") }
    var snackbarHostState = remember { SnackbarHostState() }

    // Doodle state
    var doodleColor by remember { mutableIntStateOf(AndroidColor.CYAN) }
    var currentDoodlePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }

    // Load initial bitmap
    LaunchedEffect(presetId, imageUri) {
        withContext(Dispatchers.IO) {
            val bitmap = if (imageUri != null) {
                BitmapUtils.loadBitmapFromUri(context, imageUri)
            } else {
                val style = presetId?.removePrefix("sample_") ?: "portrait"
                BitmapUtils.createSamplePresetBitmap(style)
            }
            withContext(Dispatchers.Main) {
                originalBitmap = bitmap
                currentPreviewBitmap = bitmap
            }
        }
    }

    // Helper to push state to history
    fun pushAdjustment(newAdj: BasicEditorAdjustments) {
        currentAdjustments = newAdj
        // truncate redo forward branch
        while (history.size > historyIndex + 1) {
            history.removeAt(history.size - 1)
        }
        history.add(newAdj)
        historyIndex = history.size - 1
    }

    // Re-render preview whenever adjustments change
    LaunchedEffect(currentAdjustments, originalBitmap) {
        val orig = originalBitmap ?: return@LaunchedEffect
        withContext(Dispatchers.Default) {
            val rendered = BitmapUtils.applyAdjustments(orig, currentAdjustments)
            withContext(Dispatchers.Main) {
                currentPreviewBitmap = rendered
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Basic Photo Editor",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("basic_editor_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Undo button
                    IconButton(
                        onClick = {
                            if (historyIndex > 0) {
                                historyIndex--
                                currentAdjustments = history[historyIndex]
                            }
                        },
                        enabled = historyIndex > 0,
                        modifier = Modifier.testTag("basic_editor_undo")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = "Undo",
                            tint = if (historyIndex > 0) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.4f)
                        )
                    }

                    // Redo button
                    IconButton(
                        onClick = {
                            if (historyIndex < history.size - 1) {
                                historyIndex++
                                currentAdjustments = history[historyIndex]
                            }
                        },
                        enabled = historyIndex < history.size - 1,
                        modifier = Modifier.testTag("basic_editor_redo")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Redo,
                            contentDescription = "Redo",
                            tint = if (historyIndex < history.size - 1) MaterialTheme.colorScheme.onSurface else Color.Gray.copy(alpha = 0.4f)
                        )
                    }

                    // Save Button
                    Button(
                        onClick = { showSaveDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 8.dp).testTag("basic_editor_save_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Save", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Live Preview Canvas
            var canvasSize by remember { mutableStateOf(IntSize.Zero) }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF0B0F19))
                    .onSizeChanged { canvasSize = it }
                    .then(
                        if (selectedTab == BasicEditorTab.DOODLE) {
                            Modifier.pointerInput(doodleColor) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        if (canvasSize.width > 0 && canvasSize.height > 0) {
                                            currentDoodlePoints = listOf(
                                                Pair(offset.x / canvasSize.width, offset.y / canvasSize.height)
                                            )
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (canvasSize.width > 0 && canvasSize.height > 0) {
                                            val pt = Pair(change.position.x / canvasSize.width, change.position.y / canvasSize.height)
                                            currentDoodlePoints = currentDoodlePoints + pt
                                        }
                                    },
                                    onDragEnd = {
                                        if (currentDoodlePoints.size >= 2) {
                                            val newDoodles = currentAdjustments.doodles + DoodlePathItem(
                                                points = currentDoodlePoints,
                                                color = doodleColor
                                            )
                                            pushAdjustment(currentAdjustments.copy(doodles = newDoodles))
                                            currentDoodlePoints = emptyList()
                                        }
                                    }
                                )
                            }
                        } else Modifier
                    )
                    .testTag("basic_editor_canvas_container"),
                contentAlignment = Alignment.Center
            ) {
                val preview = currentPreviewBitmap
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Editing preview",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    CircularProgressIndicator(color = BrandPrimary)
                }

                // Top state indicator badge
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(SuccessGreen)
                        )
                        Text(
                            text = "Offline Mode (0 AI Cost)",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Bottom Tool Controls Card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp, max = 300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 8.dp)
                ) {
                    // Tool Tabs Navigation Bar
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab.ordinal,
                        edgePadding = 16.dp,
                        divider = {},
                        indicator = {},
                        containerColor = Color.Transparent
                    ) {
                        BasicEditorTab.values().forEach { tab ->
                            val isSelected = selectedTab == tab
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedTab = tab },
                                label = { Text(tab.title, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        tint = if (isSelected) BrandPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandPrimary.copy(alpha = 0.15f),
                                    selectedLabelColor = BrandPrimary
                                ),
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .testTag("basic_tab_${tab.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Tool Panel Content
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        when (selectedTab) {
                            BasicEditorTab.ADJUST -> {
                                AdjustmentsPanel(
                                    adjustments = currentAdjustments,
                                    onAdjustmentChange = { newAdj ->
                                        pushAdjustment(newAdj)
                                    }
                                )
                            }
                            BasicEditorTab.FILTERS -> {
                                FiltersPanel(
                                    selectedFilter = currentAdjustments.filter,
                                    onFilterSelect = { filter ->
                                        pushAdjustment(currentAdjustments.copy(filter = filter))
                                    }
                                )
                            }
                            BasicEditorTab.TRANSFORM -> {
                                TransformPanel(
                                    adjustments = currentAdjustments,
                                    onTransformChange = { newAdj ->
                                        pushAdjustment(newAdj)
                                    }
                                )
                            }
                            BasicEditorTab.TEXT -> {
                                TextLayersPanel(
                                    adjustments = currentAdjustments,
                                    onAddText = { showTextDialog = true },
                                    onEditText = { item ->
                                        editingTextItem = item
                                        showTextDialog = true
                                    },
                                    onRemoveText = { id ->
                                        val filtered = currentAdjustments.textOverlays.filterNot { it.id == id }
                                        pushAdjustment(currentAdjustments.copy(textOverlays = filtered))
                                    }
                                )
                            }
                            BasicEditorTab.DOODLE -> {
                                DoodlePanel(
                                    selectedColor = doodleColor,
                                    onColorSelect = { doodleColor = it },
                                    onClearDoodles = {
                                        pushAdjustment(currentAdjustments.copy(doodles = emptyList()))
                                    },
                                    doodleCount = currentAdjustments.doodles.size
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Text Overlay Dialog
    if (showTextDialog) {
        TextOverlayDialog(
            initialItem = editingTextItem,
            onDismiss = {
                showTextDialog = false
                editingTextItem = null
            },
            onConfirm = { item ->
                val list = currentAdjustments.textOverlays.toMutableList()
                val idx = list.indexOfFirst { it.id == item.id }
                if (idx >= 0) {
                    list[idx] = item
                } else {
                    list.add(item)
                }
                pushAdjustment(currentAdjustments.copy(textOverlays = list))
                showTextDialog = false
                editingTextItem = null
            }
        )
    }

    // Save Dialog
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Photo Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Save your edited masterpiece to My Projects gallery on this device.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = projectTitle,
                        onValueChange = { projectTitle = it },
                        label = { Text("Project Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("save_project_title_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val orig = originalBitmap ?: return@Button
                        val edited = currentPreviewBitmap ?: orig
                        showSaveDialog = false
                        isSaving = true
                        scope.launch {
                            val saved = photoRepository.saveProject(
                                title = projectTitle,
                                originalBitmap = orig,
                                editedBitmap = edited,
                                editType = "Basic Edit",
                                filterApplied = currentAdjustments.filter.displayName,
                                isAiProcessed = false
                            )
                            isSaving = false
                            snackbarHostState.showSnackbar("Project saved successfully!")
                            onProjectSaved(saved.id)
                        }
                    },
                    modifier = Modifier.testTag("confirm_save_project")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun AdjustmentsPanel(
    adjustments: BasicEditorAdjustments,
    onAdjustmentChange: (BasicEditorAdjustments) -> Unit
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AdjustmentSlider(
            title = "Brightness",
            value = adjustments.brightness,
            onValueChange = { onAdjustmentChange(adjustments.copy(brightness = it)) },
            valueRange = -100f..100f,
            icon = Icons.Default.Brightness6
        )

        AdjustmentSlider(
            title = "Contrast",
            value = adjustments.contrast,
            onValueChange = { onAdjustmentChange(adjustments.copy(contrast = it)) },
            valueRange = -100f..100f,
            icon = Icons.Default.Contrast
        )

        AdjustmentSlider(
            title = "Saturation",
            value = adjustments.saturation,
            onValueChange = { onAdjustmentChange(adjustments.copy(saturation = it)) },
            valueRange = -100f..100f,
            icon = Icons.Default.ColorLens
        )

        AdjustmentSlider(
            title = "Warmth",
            value = adjustments.warmth,
            onValueChange = { onAdjustmentChange(adjustments.copy(warmth = it)) },
            valueRange = -100f..100f,
            icon = Icons.Default.WbSunny
        )

        AdjustmentSlider(
            title = "Blur",
            value = adjustments.blur,
            onValueChange = { onAdjustmentChange(adjustments.copy(blur = it)) },
            valueRange = 0f..100f,
            icon = Icons.Default.BlurOn
        )

        AdjustmentSlider(
            title = "Vignette",
            value = adjustments.vignette,
            onValueChange = { onAdjustmentChange(adjustments.copy(vignette = it)) },
            valueRange = 0f..100f,
            icon = Icons.Default.Gradient
        )
    }
}

@Composable
fun FiltersPanel(
    selectedFilter: ColorFilterType,
    onFilterSelect: (ColorFilterType) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(ColorFilterType.values()) { filter ->
            val isSelected = selectedFilter == filter
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) BrandPrimary.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant
                ),
                border = if (isSelected) BorderStroke(2.dp, BrandPrimary) else null,
                modifier = Modifier
                    .width(100.dp)
                    .fillMaxHeight()
                    .clickable { onFilterSelect(filter) }
                    .testTag("filter_${filter.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                when (filter) {
                                    ColorFilterType.NONE -> Color.Gray
                                    ColorFilterType.VIVID -> Color(0xFFEC4899)
                                    ColorFilterType.VINTAGE -> Color(0xFFD97706)
                                    ColorFilterType.BLACK_WHITE -> Color(0xFF1E293B)
                                    ColorFilterType.SEPIA -> Color(0xFF92400E)
                                    ColorFilterType.CYBERPUNK -> Color(0xFF06B6D4)
                                    ColorFilterType.CINEMATIC -> Color(0xFF0D9488)
                                    ColorFilterType.MOODY_DARK -> Color(0xFF0F172A)
                                    ColorFilterType.PASTEL -> Color(0xFFF472B6)
                                    ColorFilterType.WARM_SUN -> Color(0xFFF59E0B)
                                    ColorFilterType.COLD_BREEZE -> Color(0xFF38BDF8)
                                    ColorFilterType.EMERALD -> Color(0xFF10B981)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = filter.displayName,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) BrandPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun TransformPanel(
    adjustments: BasicEditorAdjustments,
    onTransformChange: (BasicEditorAdjustments) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Rotation and Flip Controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            OutlinedButton(
                onClick = {
                    val newRot = (adjustments.rotationDegrees + 270) % 360
                    onTransformChange(adjustments.copy(rotationDegrees = newRot))
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("btn_rotate_left")
            ) {
                Icon(Icons.Default.RotateLeft, contentDescription = "Rotate Left 90")
                Spacer(modifier = Modifier.width(4.dp))
                Text("90° Left", fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = {
                    val newRot = (adjustments.rotationDegrees + 90) % 360
                    onTransformChange(adjustments.copy(rotationDegrees = newRot))
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("btn_rotate_right")
            ) {
                Icon(Icons.Default.RotateRight, contentDescription = "Rotate Right 90")
                Spacer(modifier = Modifier.width(4.dp))
                Text("90° Right", fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = {
                    onTransformChange(adjustments.copy(flipHorizontal = !adjustments.flipHorizontal))
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (adjustments.flipHorizontal) BrandPrimary.copy(alpha = 0.15f) else Color.Transparent
                ),
                modifier = Modifier.testTag("btn_flip_h")
            ) {
                Icon(Icons.Default.Flip, contentDescription = "Flip Horizontal")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Flip H", fontSize = 12.sp)
            }
        }

        Text(
            text = "Crop Aspect Ratio",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AspectRatioOption.values()) { ratioOpt ->
                val isSelected = adjustments.cropRatio == ratioOpt
                FilterChip(
                    selected = isSelected,
                    onClick = { onTransformChange(adjustments.copy(cropRatio = ratioOpt)) },
                    label = { Text(ratioOpt.label, fontSize = 12.sp) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandPrimary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("crop_ratio_${ratioOpt.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
fun TextLayersPanel(
    adjustments: BasicEditorAdjustments,
    onAddText: () -> Unit,
    onEditText: (TextOverlayItem) -> Unit,
    onRemoveText: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Text Overlays (${adjustments.textOverlays.size})",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold
            )

            Button(
                onClick = onAddText,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.testTag("btn_add_text_layer")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Text", fontSize = 12.sp)
            }
        }

        if (adjustments.textOverlays.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No text layers yet. Tap 'Add Text' to stamp custom stylized text!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(adjustments.textOverlays) { item ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.clickable { onEditText(item) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = item.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = { onRemoveText(item.id) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Delete", tint = ErrorRed, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DoodlePanel(
    selectedColor: Int,
    onColorSelect: (Int) -> Unit,
    onClearDoodles: () -> Unit,
    doodleCount: Int
) {
    val doodlePalette = listOf(
        AndroidColor.CYAN,
        AndroidColor.YELLOW,
        0xFFEC4899.toInt(), // Neon Pink
        0xFF10B981.toInt(), // Neon Green
        AndroidColor.WHITE,
        AndroidColor.RED
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Draw directly with your finger on the photo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (doodleCount > 0) {
                TextButton(
                    onClick = onClearDoodles,
                    modifier = Modifier.testTag("btn_clear_doodles")
                ) {
                    Text("Clear ($doodleCount)", color = ErrorRed, fontSize = 12.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Brush Color:", fontSize = 12.sp, fontWeight = FontWeight.Bold)

            doodlePalette.forEach { colorInt ->
                val isSelected = selectedColor == colorInt
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(colorInt))
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) BrandPrimary else Color.Gray.copy(alpha = 0.4f),
                            shape = CircleShape
                        )
                        .clickable { onColorSelect(colorInt) }
                )
            }
        }
    }
}

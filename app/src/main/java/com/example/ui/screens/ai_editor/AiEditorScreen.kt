package com.example.ui.screens.ai_editor

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.UserPreferences
import com.example.data.repository.AiRepository
import com.example.data.repository.AiResult
import com.example.data.repository.PhotoRepository
import com.example.ui.components.BeforeAfterSlider
import com.example.ui.components.InamCreditBadge
import com.example.ui.theme.*
import com.example.utils.BitmapUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class AiFeatureMode(val key: String, val title: String, val description: String, val icon: ImageVector) {
    BG_REMOVE("bg_remove", "Remove Background", "Isolates subject with transparent or studio backdrop", Icons.Default.ContentCut),
    ENHANCE("enhance", "AI HD Enhance", "Upscales clarity, HDR dynamic range & studio lighting", Icons.Default.AutoAwesome),
    REPLACE_BG("replace_bg", "Replace Background", "Generates custom creative AI backdrop from text prompt", Icons.Default.Landscape),
    OBJECT_ERASE("object_erase", "Object Erase", "Removes unwanted items, photobombers and blemishes", Icons.Default.CleaningServices)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiEditorScreen(
    presetId: String?,
    imageUri: Uri?,
    initialFeature: String?,
    userPreferences: UserPreferences,
    aiRepository: AiRepository,
    photoRepository: PhotoRepository,
    onNavigateBack: () -> Unit,
    onProjectSaved: (projectId: Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUser by userPreferences.currentUser.collectAsStateWithLifecycle()

    var originalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var processedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedFeature by remember {
        mutableStateOf(
            AiFeatureMode.values().firstOrNull { it.key == initialFeature } ?: AiFeatureMode.BG_REMOVE
        )
    }

    var customBgPrompt by remember { mutableStateOf("Luxury modern penthouse overlooking neon skyline") }
    var objectErasePrompt by remember { mutableStateOf("Remove unwanted distractions") }

    var isProcessing by remember { mutableStateOf(false) }
    var processingStep by remember { mutableStateOf("Compressing image for cost control...") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isQuotaExhausted by remember { mutableStateOf(false) }
    var isResultCached by remember { mutableStateOf(false) }

    var showSaveDialog by remember { mutableStateOf(false) }
    var projectTitle by remember { mutableStateOf("AI_${selectedFeature.title}_${System.currentTimeMillis() % 10000}") }
    var savedProjectId by remember { mutableStateOf<Long?>(null) }

    val scrollState = rememberScrollState()

    // Image picker to change current image
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = BitmapUtils.loadBitmapFromUri(context, uri)
                if (loaded != null) {
                    originalBitmap = loaded
                    processedBitmap = null
                }
            }
        }
    }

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
            }
        }
    }

    fun startAiProcessing() {
        val orig = originalBitmap ?: return
        if (currentUser.remainingCredits <= 0) {
            isQuotaExhausted = true
            return
        }

        isProcessing = true
        statusMessage = null
        processingStep = "Compressing & downscaling image for zero-waste API call..."

        scope.launch {
            kotlinx.coroutines.delay(400)
            processingStep = "Executing AI ${selectedFeature.title} neural vision engine..."

            val prompt = when (selectedFeature) {
                AiFeatureMode.REPLACE_BG -> customBgPrompt
                AiFeatureMode.OBJECT_ERASE -> objectErasePrompt
                else -> null
            }

            val result = aiRepository.processAiFeature(
                originalBitmap = orig,
                featureType = selectedFeature.key,
                customPrompt = prompt
            )

            isProcessing = false

            when (result) {
                is AiResult.Success -> {
                    processedBitmap = result.resultBitmap
                    statusMessage = result.message
                    isResultCached = result.isCached
                }
                is AiResult.Error -> {
                    statusMessage = result.errorMessage
                    if (result.isQuotaExhausted) {
                        isQuotaExhausted = true
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = BrandSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "AI Photo Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("ai_editor_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    InamCreditBadge(
                        remainingCredits = currentUser.remainingCredits,
                        totalCredits = currentUser.dailyAiCreditsTotal,
                        isPro = currentUser.isPro,
                        modifier = Modifier.padding(end = 8.dp)
                    )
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
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Interactive Preview Area (Single or Before/After Comparison)
            val orig = originalBitmap
            val processed = processedBitmap

            if (orig != null && processed != null) {
                // Interactive Before / After Split Slider
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Interactive Comparison",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "Drag center slider to compare",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    BeforeAfterSlider(
                        beforeBitmap = orig,
                        afterBitmap = processed,
                        beforeLabel = "ORIGINAL",
                        afterLabel = selectedFeature.title.uppercase()
                    )
                }
            } else if (orig != null) {
                // Single Image Preview with Upload overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0F172A)),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        bitmap = orig.asImageBitmap(),
                        contentDescription = "Original photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit
                    )

                    // Change Photo FAB
                    SmallFloatingActionButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .testTag("btn_change_photo")
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = "Change Photo", modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = BrandPrimary)
                }
            }

            // Processing Progress Overlay
            AnimatedVisibility(
                visible = isProcessing,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            color = BrandSecondary,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(28.dp)
                        )

                        Column {
                            Text(
                                text = "Processing AI Feature...",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = processingStep,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Status / Cache info message banner
            statusMessage?.let { msg ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isResultCached) BrandSecondary.copy(alpha = 0.15f) else BrandPrimary.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isResultCached) Icons.Default.Bolt else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (isResultCached) BrandSecondary else BrandPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // AI Feature Selector
            Text(
                text = "Select AI Feature",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiFeatureMode.values().forEach { mode ->
                    val isSelected = selectedFeature == mode
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) BrandPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
                        ),
                        border = if (isSelected) BorderStroke(2.dp, BrandPrimary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedFeature = mode
                                processedBitmap = null // Reset so user sees fresh comparison
                            }
                            .testTag("ai_feature_card_${mode.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) BrandPrimary else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = mode.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    selectedFeature = mode
                                    processedBitmap = null
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = BrandPrimary)
                            )
                        }
                    }
                }
            }

            // Contextual Prompt Controls for AI Background Replace or Object Erase
            if (selectedFeature == AiFeatureMode.REPLACE_BG) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Describe New Background",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = customBgPrompt,
                            onValueChange = { customBgPrompt = it },
                            placeholder = { Text("e.g. Sunset beach with palm trees and gentle waves") },
                            modifier = Modifier.fillMaxWidth().testTag("ai_custom_bg_prompt_input")
                        )

                        Text(
                            text = "Quick Style Presets",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val bgPresets = listOf(
                            "Sunset Beach", "Cyberpunk Neon", "Luxury Penthouse", "Tokyo Night", "Minimalist Studio"
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(bgPresets) { preset ->
                                SuggestionChip(
                                    onClick = { customBgPrompt = preset },
                                    label = { Text(preset, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            } else if (selectedFeature == AiFeatureMode.OBJECT_ERASE) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Objects or Distractions to Erase",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = objectErasePrompt,
                            onValueChange = { objectErasePrompt = it },
                            placeholder = { Text("e.g. Power lines, person in background, watermark") },
                            modifier = Modifier.fillMaxWidth().testTag("ai_erase_prompt_input")
                        )
                    }
                }
            }

            // Action Buttons: Process or Save / Share
            if (processedBitmap == null) {
                Button(
                    onClick = { startAiProcessing() },
                    enabled = !isProcessing && originalBitmap != null,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("btn_process_ai")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Process ${selectedFeature.title} (1 Credit)",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Re-process
                    OutlinedButton(
                        onClick = { startAiProcessing() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Re-Process", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    // Save Project
                    Button(
                        onClick = { showSaveDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("btn_save_ai_project")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Project", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Share Button
                OutlinedButton(
                    onClick = {
                        val pb = processedBitmap ?: return@OutlinedButton
                        scope.launch {
                            val savedPath = BitmapUtils.saveBitmapToFile(context, pb, prefix = "share_")
                            val file = File(savedPath)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, Uri.fromFile(file))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share AI Masterpiece"))
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("btn_share_ai_result")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Result", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Daily limit reached dialog
    if (isQuotaExhausted) {
        AlertDialog(
            onDismissRequest = { isQuotaExhausted = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber)
                    Text("Daily AI Limit Reached")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "You have used all ${currentUser.dailyAiCreditsTotal} free AI credits for today.",
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Inam AI uses a cost-controlled architecture to prevent unexpected charges. Your credits will automatically reset at midnight. You can also upgrade to Pro Tier (50 credits/day) or use the 100% offline Basic Photo Editor with unlimited uses!",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        userPreferences.toggleProTier()
                        isQuotaExhausted = false
                    }
                ) {
                    Text("Upgrade to Pro (50 Credits)")
                }
            },
            dismissButton = {
                TextButton(onClick = { isQuotaExhausted = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Save Project Dialog
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save AI Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Save before and after versions to My Projects gallery.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = projectTitle,
                        onValueChange = { projectTitle = it },
                        label = { Text("Project Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ai_project_title_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val orig = originalBitmap ?: return@Button
                        val edited = processedBitmap ?: return@Button
                        showSaveDialog = false
                        scope.launch {
                            val saved = photoRepository.saveProject(
                                title = projectTitle,
                                originalBitmap = orig,
                                editedBitmap = edited,
                                editType = selectedFeature.title,
                                filterApplied = "AI Neural Render",
                                isAiProcessed = true
                            )
                            onProjectSaved(saved.id)
                        }
                    },
                    modifier = Modifier.testTag("confirm_ai_save")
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

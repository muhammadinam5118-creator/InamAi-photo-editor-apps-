package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TextOverlayItem
import com.example.ui.theme.BrandPrimary

@Composable
fun TextOverlayDialog(
    initialItem: TextOverlayItem? = null,
    onDismiss: () -> Unit,
    onConfirm: (TextOverlayItem) -> Unit
) {
    var text by remember { mutableStateOf(initialItem?.text ?: "Inam AI Studio") }
    var selectedColor by remember { mutableIntStateOf(initialItem?.color ?: AndroidColor.WHITE) }
    var hasBackgroundPill by remember { mutableStateOf(initialItem?.backgroundColor != AndroidColor.TRANSPARENT) }
    var isBold by remember { mutableStateOf(initialItem?.isBold ?: true) }
    var textSize by remember { mutableFloatStateOf(initialItem?.textSizeSp ?: 32f) }

    val colorPalette = listOf(
        AndroidColor.WHITE,
        AndroidColor.BLACK,
        0xFF6366F1.toInt(), // Indigo
        0xFF06B6D4.toInt(), // Cyan
        0xFFEC4899.toInt(), // Pink
        0xFFF59E0B.toInt(), // Gold
        0xFF10B981.toInt()  // Emerald
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = Icons.Default.TextFields, contentDescription = null, tint = BrandPrimary)
                Text(text = if (initialItem != null) "Edit Text Layer" else "Add Text Layer")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Text content") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("text_overlay_input")
                )

                Text(
                    text = "Text Color",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    colorPalette.forEach { c ->
                        val isSelected = selectedColor == c
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) BrandPrimary else Color.Gray.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = c }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Background Pill", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = hasBackgroundPill,
                        onCheckedChange = { hasBackgroundPill = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "Bold Style", style = MaterialTheme.typography.bodyMedium)
                    IconButton(
                        onClick = { isBold = !isBold },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (isBold) BrandPrimary.copy(alpha = 0.2f) else Color.Transparent
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.FormatBold,
                            contentDescription = "Bold",
                            tint = if (isBold) BrandPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column {
                    Text(text = "Font Size: ${textSize.toInt()} sp", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = textSize,
                        onValueChange = { textSize = it },
                        valueRange = 16f..64f
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        val bgColor = if (hasBackgroundPill) {
                            if (selectedColor == AndroidColor.WHITE) 0xCC000000.toInt() else 0xCCFFFFFF.toInt()
                        } else {
                            AndroidColor.TRANSPARENT
                        }
                        onConfirm(
                            (initialItem ?: TextOverlayItem()).copy(
                                text = text,
                                color = selectedColor,
                                backgroundColor = bgColor,
                                textSizeSp = textSize,
                                isBold = isBold
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("confirm_text_overlay")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

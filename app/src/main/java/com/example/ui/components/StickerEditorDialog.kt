package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.StickerType
import com.example.sticker.StickerCropShape
import com.example.ui.PendingStickerDraft

@Composable
fun StickerEditorDialog(
    draft: PendingStickerDraft,
    currentCount: Int,
    isProcessing: Boolean,
    onDismiss: () -> Unit,
    onConfirmSave: (
        cropShape: StickerCropShape,
        captionText: String,
        captionColor: Int,
        emojis: String,
        clipStartMs: Long
    ) -> Unit
) {
    val context = LocalContext.current
    var cropShape by remember { mutableStateOf(StickerCropShape.ROUNDED) }
    var captionText by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf("😊,✨") }
    var clipStartSeconds by remember { mutableFloatStateOf(0f) }

    val colorChoices = remember {
        listOf(
            AndroidColor.WHITE,
            AndroidColor.parseColor("#FFE066"),
            AndroidColor.parseColor("#72EFDD"),
            AndroidColor.parseColor("#FF9F9F"),
            AndroidColor.parseColor("#2A9D8F")
        )
    }
    var selectedColorInt by remember { mutableIntStateOf(colorChoices.first()) }
    val emojiOptions = remember { listOf("😊,✨", "😂,🤣", "❤️,😍", "🔥,⚡", "🎉,🥳", "👍,🙌") }

    Dialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "تجهيز ${draft.type.titleAr}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "سيتم التحويل تلقائياً إلى 512×512 متوافق مع واتساب",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isProcessing,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("editor_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق")
                    }
                }

                // Preview Box
                val previewClipShape = when (cropShape) {
                    StickerCropShape.CIRCLE -> CircleShape
                    StickerCropShape.ROUNDED -> RoundedCornerShape(24.dp)
                    StickerCropShape.SQUARE, StickerCropShape.FIT -> RoundedCornerShape(10.dp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    if (draft.type == StickerType.VIDEO_AUDIO) {
                        VideoAudioPlayerView(
                            videoUri = draft.uri,
                            modifier = Modifier
                                .size(196.dp)
                                .clip(previewClipShape)
                        )
                    } else {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(draft.uri)
                                .crossfade(true)
                                .build(),
                            contentDescription = "معاينة الاستيكر",
                            modifier = Modifier
                                .size(196.dp)
                                .clip(previewClipShape),
                            contentScale = if (cropShape == StickerCropShape.FIT) ContentScale.Fit else ContentScale.Crop
                        )
                    }

                    if (captionText.isNotBlank()) {
                        Text(
                            text = captionText,
                            color = Color(selectedColorInt),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                                .background(
                                    Color.Black.copy(alpha = 0.55f),
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (draft.type == StickerType.VIDEO_AUDIO) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "سيتم حفظ الفيديو بصوته الأصلي للتشغيل داخل التطبيق، واستخراج نسخة متحركة WebP لإضافتها في حزمة واتساب.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "نقطة بداية المقطع: ${clipStartSeconds.toInt()} ثانية",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = clipStartSeconds,
                            onValueChange = { clipStartSeconds = it },
                            valueRange = 0f..15f
                        )
                    }
                }

                // Crop Shape chips
                Text(
                    text = "شكل القص",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StickerCropShape.entries.forEach { shape ->
                        FilterChip(
                            selected = cropShape == shape,
                            onClick = { cropShape = shape },
                            label = { Text(shape.labelAr) },
                            modifier = Modifier.testTag("crop_shape_${shape.name}")
                        )
                    }
                }

                // Optional text caption
                OutlinedTextField(
                    value = captionText,
                    onValueChange = { if (it.length <= 28) captionText = it },
                    label = { Text("نص على الاستيكر (اختياري)") },
                    leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sticker_caption_input")
                )

                // Color dots
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "لون النص:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    colorChoices.forEach { colorInt ->
                        val isSelected = selectedColorInt == colorInt
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(colorInt))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorInt = colorInt }
                        )
                    }
                }

                // Emoji tag
                Text(
                    text = "إيموجي الاستيكر في واتساب",
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    emojiOptions.forEach { pair ->
                        FilterChip(
                            selected = selectedEmoji == pair,
                            onClick = { selectedEmoji = pair },
                            label = { Text(pair.replace(",", " ")) }
                        )
                    }
                }

                Button(
                    onClick = {
                        onConfirmSave(
                            cropShape,
                            captionText,
                            selectedColorInt,
                            selectedEmoji,
                            (clipStartSeconds * 1000L).toLong()
                        )
                    },
                    enabled = !isProcessing,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_sticker_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("جاري تجهيز الاستيكر...")
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("إضافة إلى الحزمة (${currentCount + 1} / 30)")
                    }
                }
            }
        }
    }
}

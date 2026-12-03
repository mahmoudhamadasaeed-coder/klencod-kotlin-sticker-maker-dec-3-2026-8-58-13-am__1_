package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PackWithStickers
import com.example.data.StickerEntity
import com.example.data.StickerRepository
import com.example.data.StickerType
import com.example.ui.StickerUiState
import com.example.ui.components.DeveloperContactCard
import com.example.ui.components.StickerImageDisplay
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.WhatsAppGreen

@Composable
fun StickerStudioScreen(
    uiState: StickerUiState,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onSelectPack: (String) -> Unit,
    onCreatePack: (String) -> Unit,
    onRenamePack: (String, String) -> Unit,
    onDeletePack: (String) -> Unit,
    onPickStaticImage: () -> Unit,
    onPickAnimatedSticker: () -> Unit,
    onPickVideoWithAudio: () -> Unit,
    onStickerClick: (StickerEntity) -> Unit,
    onAddPackToWhatsApp: (PackWithStickers) -> Unit,
    onOpenWhatsAppApp: () -> Unit,
    onDeveloperMessageChange: (String) -> Unit,
    onMessageDeveloperWhatsApp: () -> Unit,
    onSendDeveloperMessageInApp: () -> Unit,
    onOpenFullChatTab: () -> Unit,
    onCopyDeveloperPhone: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreatePackDialog by remember { mutableStateOf(false) }
    var renamingPack by remember { mutableStateOf<PackWithStickers?>(null) }

    val activePack = uiState.activePack
    val stickers = activePack?.stickers.orEmpty()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val gridColumns = if (maxWidth > 600.dp) 5 else 3

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("studio_lazy_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Calm Brand Header + Light / Dark / System Theme Switcher
            item {
                HeaderWithThemeSwitcher(
                    currentTheme = uiState.themeMode,
                    onThemeSelected = onThemeModeSelected
                )
            }

            // 2. Sticker Pack Selector Row (30-sticker packs)
            item {
                PackSelectorStrip(
                    packs = uiState.packs,
                    selectedPackId = activePack?.pack?.id,
                    onSelectPack = onSelectPack,
                    onNewPackClick = { showCreatePackDialog = true }
                )
            }

            // 3. Active Pack Card (X / 30 stickers + Direct WhatsApp Phone Export)
            if (activePack != null) {
                item {
                    ActivePackCard(
                        packWithStickers = activePack,
                        canDeletePack = uiState.packs.size > 1,
                        onRenameClick = { renamingPack = activePack },
                        onDeletePackClick = { onDeletePack(activePack.pack.id) },
                        onAddToWhatsAppClick = { onAddPackToWhatsApp(activePack) },
                        onOpenWhatsAppClick = onOpenWhatsAppApp
                    )
                }
            }

            // 4. Three Sticker Creation Modes: Static, Animated, Video with Audio
            item {
                CreationModesSection(
                    isPackFull = stickers.size >= StickerRepository.MAX_STICKERS_PER_PACK,
                    onPickStatic = onPickStaticImage,
                    onPickAnimated = onPickAnimatedSticker,
                    onPickVideo = onPickVideoWithAudio
                )
            }

            // 5. Stickers Grid (up to 30 stickers)
            item {
                StickerGridCard(
                    stickers = stickers,
                    columns = gridColumns,
                    onStickerClick = onStickerClick
                )
            }

            // 6. Developer Contact Card ("مراسلة المطور +201070803460" + message input below + in-app send)
            item {
                DeveloperContactCard(
                    messageText = uiState.developerMessageInput,
                    onMessageChange = onDeveloperMessageChange,
                    onMessageDeveloperWhatsAppClick = onMessageDeveloperWhatsApp,
                    onSendInAppClick = onSendDeveloperMessageInApp,
                    onOpenFullChatClick = onOpenFullChatTab,
                    onCopyNumberClick = onCopyDeveloperPhone
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showCreatePackDialog) {
        PackNameDialog(
            title = "إنشاء حزمة جديدة (حتى 30 استيكر)",
            initialValue = "",
            confirmLabel = "إنشاء الحزمة",
            onDismiss = { showCreatePackDialog = false },
            onConfirm = { name ->
                onCreatePack(name)
                showCreatePackDialog = false
            }
        )
    }

    renamingPack?.let { target ->
        PackNameDialog(
            title = "تعديل اسم الحزمة",
            initialValue = target.pack.name,
            confirmLabel = "حفظ الاسم",
            onDismiss = { renamingPack = null },
            onConfirm = { newName ->
                onRenamePack(target.pack.id, newName)
                renamingPack = null
            }
        )
    }
}

@Composable
private fun HeaderWithThemeSwitcher(
    currentTheme: ThemeMode,
    onThemeSelected: (ThemeMode) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_app_icon_face),
                    contentDescription = "أيقونة Sticker Maker",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sticker Maker",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "اصنع استيكرات ثابتة ومتحركة وفيديو بصوت لواتساب",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Light / Dark / System Mode Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Brightness4,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "المظهر:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ThemeMode.entries.forEach { mode ->
                    val icon = when (mode) {
                        ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                    }
                    FilterChip(
                        selected = currentTheme == mode,
                        onClick = { onThemeSelected(mode) },
                        label = { Text(mode.labelAr) },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("theme_mode_${mode.name}")
                    )
                }
            }
        }
    }
}

@Composable
private fun PackSelectorStrip(
    packs: List<PackWithStickers>,
    selectedPackId: String?,
    onSelectPack: (String) -> Unit,
    onNewPackClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        packs.forEach { entry ->
            val isSelected = entry.pack.id == selectedPackId
            FilterChip(
                selected = isSelected,
                onClick = { onSelectPack(entry.pack.id) },
                label = {
                    Text("${entry.pack.name} (${entry.stickers.size}/30)")
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("pack_chip_${entry.pack.id}")
            )
        }

        OutlinedButton(
            onClick = onNewPackClick,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier
                .height(40.dp)
                .testTag("new_pack_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("حزمة جديدة")
        }
    }
}

@Composable
private fun ActivePackCard(
    packWithStickers: PackWithStickers,
    canDeletePack: Boolean,
    onRenameClick: () -> Unit,
    onDeletePackClick: () -> Unit,
    onAddToWhatsAppClick: () -> Unit,
    onOpenWhatsAppClick: () -> Unit
) {
    val count = packWithStickers.stickers.size
    val progress = (count.toFloat() / StickerRepository.MAX_STICKERS_PER_PACK.toFloat()).coerceIn(0f, 1f)
    val isReadyForWhatsApp = count in StickerRepository.MIN_STICKERS_FOR_WHATSAPP..StickerRepository.MAX_STICKERS_PER_PACK

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = packWithStickers.pack.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$count من 30 استيكر • ${
                            if (isReadyForWhatsApp) "جاهزة للإضافة إلى واتساب الهاتف"
                            else "أضف ${StickerRepository.MIN_STICKERS_FOR_WHATSAPP - count} استيكرات على الأقل لإضافتها لواتساب"
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isReadyForWhatsApp) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Row {
                    IconButton(
                        onClick = onRenameClick,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rename_pack_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "تعديل اسم الحزمة")
                    }
                    if (canDeletePack) {
                        IconButton(
                            onClick = onDeletePackClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_pack_button")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "حذف الحزمة",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                strokeCap = StrokeCap.Round,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddToWhatsAppClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("add_to_whatsapp_button")
                ) {
                    Text(
                        text = "إضافة إلى واتساب مباشرة",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onOpenWhatsAppClick,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("open_whatsapp_app_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("فتح واتساب")
                }
            }
        }
    }
}

@Composable
private fun CreationModesSection(
    isPackFull: Boolean,
    onPickStatic: () -> Unit,
    onPickAnimated: () -> Unit,
    onPickVideo: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "إضافة استيكر جديد للحزمة",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CreationModeTile(
                title = "استيكر ثابت",
                subtitle = "جميع صيغ الصور",
                icon = Icons.Rounded.Image,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                enabled = !isPackFull,
                onClick = onPickStatic,
                modifier = Modifier
                    .weight(1f)
                    .testTag("create_static_sticker_button")
            )
            CreationModeTile(
                title = "استيكر متحرك",
                subtitle = "GIF / WebP",
                icon = Icons.Rounded.Animation,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                enabled = !isPackFull,
                onClick = onPickAnimated,
                modifier = Modifier
                    .weight(1f)
                    .testTag("create_animated_sticker_button")
            )
            CreationModeTile(
                title = "فيديو مع صوت",
                subtitle = "تشغيل بصوت + WA",
                icon = Icons.Rounded.VideoLibrary,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                enabled = !isPackFull,
                onClick = onPickVideo,
                modifier = Modifier
                    .weight(1f)
                    .testTag("create_video_sticker_button")
            )
        }
    }
}

@Composable
private fun CreationModeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(enabled = enabled, onClick = onClick),
        color = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) contentColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StickerGridCard(
    stickers: List<StickerEntity>,
    columns: Int,
    onStickerClick: (StickerEntity) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "استيكرات الحزمة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${stickers.size} / 30",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (stickers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(vertical = 28.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "الحزمة فارغة حالياً",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "اختر «استيكر ثابت» أو «استيكر متحرك» أو «فيديو مع صوت» بالأعلى لتجهيز حتى 30 استيكر وإضافتها لواتساب.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val rows = stickers.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { sticker ->
                                StickerGridCell(
                                    sticker = sticker,
                                    onClick = { onStickerClick(sticker) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StickerGridCell(
    sticker: StickerEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .testTag("sticker_cell_${sticker.id}")
    ) {
        StickerImageDisplay(
            webpPath = sticker.webpPath,
            previewPath = sticker.previewPath,
            isAnimated = sticker.type != StickerType.STATIC,
            contentDescription = sticker.type.titleAr,
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        )

        if (sticker.type != StickerType.STATIC) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Icon(
                    imageVector = if (sticker.type == StickerType.VIDEO_AUDIO) {
                        Icons.Rounded.GraphicEq
                    } else {
                        Icons.Rounded.PlayCircleOutline
                    },
                    contentDescription = sticker.type.titleAr,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(4.dp)
                        .size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun PackNameDialog(
    title: String,
    initialValue: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 32) text = it },
                label = { Text("اسم الحزمة") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pack_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                modifier = Modifier.testTag("confirm_pack_name_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

package com.example

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.StickerRepository
import com.example.data.StickerType
import com.example.ui.StickerViewModel
import com.example.ui.components.DeveloperChatScreen
import com.example.ui.components.StickerEditorDialog
import com.example.ui.components.StickerPreviewDialog
import com.example.ui.screens.StickerStudioScreen
import com.example.ui.theme.StickerMakerTheme
import com.example.whatsapp.WhatsAppActionResult
import com.example.whatsapp.WhatsAppIntegrationHelper

enum class MainDestination(val labelAr: String) {
    STUDIO("الحزم والاستيكرات"),
    DEVELOPER("مراسلة المطور")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StickerMakerApp()
        }
    }
}

@Composable
fun StickerMakerApp(viewModel: StickerViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(MainDestination.STUDIO) }

    if (currentTab == MainDestination.DEVELOPER) {
        BackHandler { currentTab = MainDestination.STUDIO }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // All-format static image picker (supports PNG, JPG, JPEG, WEBP, BMP, HEIC, HEIF, etc.)
    val staticImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.openDraftEditor(uri, StickerType.STATIC)
        }
    }

    // Animated GIF / WebP picker
    val animatedStickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.openDraftEditor(uri, StickerType.ANIMATED)
        }
    }

    // Video with audio picker (zero-permission Photo Picker)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.openDraftEditor(uri, StickerType.VIDEO_AUDIO)
        }
    }

    // Direct WhatsApp Pack Addition Result Launcher
    val whatsappPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.showMessage("تمت إضافة الحزمة إلى تطبيق واتساب بنجاح!")
        } else {
            val err = result.data?.getStringExtra("validation_error")
            if (!err.isNullOrBlank()) {
                viewModel.showMessage("ملاحظة من واتساب: $err")
            }
        }
    }

    val handleMessageDeveloperWhatsApp: () -> Unit = {
        val msg = uiState.developerMessageInput.trim()
        val result = WhatsAppIntegrationHelper.openDeveloperWhatsAppChat(
            context = context,
            phoneDigits = StickerRepository.DEVELOPER_PHONE_DIGITS,
            message = msg
        )
        when (result) {
            is WhatsAppActionResult.Launched -> {
                if (msg.isNotEmpty()) {
                    viewModel.sendDeveloperMessageInApp(sentViaWhatsApp = true)
                } else {
                    viewModel.showMessage("تم فتح محادثة المطور في تطبيق واتساب على الهاتف")
                }
            }
            WhatsAppActionResult.NotInstalled -> {
                if (msg.isNotEmpty()) {
                    viewModel.sendDeveloperMessageInApp(sentViaWhatsApp = false)
                }
                viewModel.showMessage("تطبيق واتساب غير مثبت على الهاتف. تم حفظ رسالتك داخل التطبيق ويمكنك إرسالها هنا.")
            }
            is WhatsAppActionResult.Failed -> {
                viewModel.showMessage(result.reason)
            }
        }
    }

    val handleCopyPhone: () -> Unit = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
            ClipData.newPlainText("Developer Phone", StickerRepository.DEVELOPER_PHONE_DISPLAY)
        )
        viewModel.showMessage("تم نسخ رقم المطور: ${StickerRepository.DEVELOPER_PHONE_DISPLAY}")
    }

    StickerMakerTheme(themeMode = uiState.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            MainDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = when (dest) {
                                                MainDestination.STUDIO -> if (selected) Icons.Rounded.Style else Icons.Outlined.Style
                                                MainDestination.DEVELOPER -> if (selected) Icons.Rounded.Forum else Icons.Outlined.Forum
                                            },
                                            contentDescription = dest.labelAr
                                        )
                                    },
                                    label = { Text(dest.labelAr) },
                                    modifier = Modifier.testTag("nav_item_${dest.name}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            MainDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = when (dest) {
                                                MainDestination.STUDIO -> if (selected) Icons.Rounded.Style else Icons.Outlined.Style
                                                MainDestination.DEVELOPER -> if (selected) Icons.Rounded.Forum else Icons.Outlined.Forum
                                            },
                                            contentDescription = dest.labelAr
                                        )
                                    },
                                    label = { Text(dest.labelAr) },
                                    modifier = Modifier.testTag("rail_item_${dest.name}")
                                )
                            }
                        }
                    }

                    when (currentTab) {
                        MainDestination.STUDIO -> {
                            StickerStudioScreen(
                                uiState = uiState,
                                onThemeModeSelected = viewModel::setThemeMode,
                                onSelectPack = viewModel::selectPack,
                                onCreatePack = viewModel::createNewPack,
                                onRenamePack = viewModel::renamePack,
                                onDeletePack = viewModel::deletePack,
                                onPickStaticImage = {
                                    staticImageLauncher.launch(arrayOf("image/*"))
                                },
                                onPickAnimatedSticker = {
                                    animatedStickerLauncher.launch(arrayOf("image/gif", "image/webp", "image/*"))
                                },
                                onPickVideoWithAudio = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                onStickerClick = viewModel::openStickerPreview,
                                onAddPackToWhatsApp = { pack ->
                                    if (pack.stickers.size < StickerRepository.MIN_STICKERS_FOR_WHATSAPP) {
                                        viewModel.showMessage(
                                            "يشترط واتساب وجود 3 استيكرات على الأقل في الحزمة (وحتى 30 استيكر). أضف ${StickerRepository.MIN_STICKERS_FOR_WHATSAPP - pack.stickers.size} استيكر آخر."
                                        )
                                    } else {
                                        val (intent, _) = WhatsAppIntegrationHelper.createAddStickerPackIntent(
                                            context = context,
                                            packId = pack.pack.id,
                                            packName = pack.pack.name
                                        )
                                        if (intent != null) {
                                            try {
                                                whatsappPackLauncher.launch(intent)
                                            } catch (_: Exception) {
                                                viewModel.showMessage("تعذر فتح تطبيق واتساب على الهاتف لإضافة الحزمة.")
                                            }
                                        } else {
                                            viewModel.showMessage("تطبيق واتساب غير مثبت على هذا الهاتف. الحزمة محفوظة وجاهزة فور تثبيت واتساب.")
                                        }
                                    }
                                },
                                onOpenWhatsAppApp = {
                                    when (val res = WhatsAppIntegrationHelper.openWhatsAppApp(context)) {
                                        is WhatsAppActionResult.Launched -> Unit
                                        WhatsAppActionResult.NotInstalled -> {
                                            viewModel.showMessage("تطبيق واتساب غير مثبت على الهاتف.")
                                        }
                                        is WhatsAppActionResult.Failed -> {
                                            viewModel.showMessage(res.reason)
                                        }
                                    }
                                },
                                onDeveloperMessageChange = viewModel::updateDeveloperInput,
                                onMessageDeveloperWhatsApp = handleMessageDeveloperWhatsApp,
                                onSendDeveloperMessageInApp = { viewModel.sendDeveloperMessageInApp(false) },
                                onOpenFullChatTab = { currentTab = MainDestination.DEVELOPER },
                                onCopyDeveloperPhone = handleCopyPhone,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        MainDestination.DEVELOPER -> {
                            DeveloperChatScreen(
                                messages = uiState.developerMessages,
                                messageInput = uiState.developerMessageInput,
                                onMessageChange = viewModel::updateDeveloperInput,
                                onSendInApp = { viewModel.sendDeveloperMessageInApp(false) },
                                onSendViaWhatsApp = handleMessageDeveloperWhatsApp,
                                onCopyNumber = handleCopyPhone,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        uiState.pendingDraft?.let { draft ->
            StickerEditorDialog(
                draft = draft,
                currentCount = uiState.activePack?.stickers?.size ?: 0,
                isProcessing = uiState.isProcessingSticker,
                onDismiss = viewModel::dismissDraftEditor,
                onConfirmSave = { cropShape, caption, colorInt, emojis, clipStartMs ->
                    viewModel.saveDraftSticker(cropShape, caption, colorInt, emojis, clipStartMs)
                }
            )
        }

        uiState.previewingSticker?.let { sticker ->
            StickerPreviewDialog(
                sticker = sticker,
                onDismiss = viewModel::closeStickerPreview,
                onDelete = viewModel::deleteSticker
            )
        }
    }
}
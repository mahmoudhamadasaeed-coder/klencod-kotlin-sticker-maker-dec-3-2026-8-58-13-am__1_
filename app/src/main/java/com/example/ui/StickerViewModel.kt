package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeveloperMessageEntity
import com.example.data.PackWithStickers
import com.example.data.StickerDatabase
import com.example.data.StickerEntity
import com.example.data.StickerRepository
import com.example.data.StickerType
import com.example.data.ThemePreferences
import com.example.sticker.StickerCropShape
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PendingStickerDraft(
    val uri: Uri,
    val type: StickerType
)

data class StickerUiState(
    val packs: List<PackWithStickers> = emptyList(),
    val selectedPackId: String? = null,
    val developerMessages: List<DeveloperMessageEntity> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isProcessingSticker: Boolean = false,
    val pendingDraft: PendingStickerDraft? = null,
    val previewingSticker: StickerEntity? = null,
    val developerMessageInput: String = "",
    val snackbarMessage: String? = null
) {
    val activePack: PackWithStickers?
        get() = packs.firstOrNull { it.pack.id == selectedPackId } ?: packs.firstOrNull()
}

class StickerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = StickerDatabase.getInstance(application)
    private val repository = StickerRepository(application, database.stickerDao())
    private val themePreferences = ThemePreferences(application)

    private val selectedPackId = MutableStateFlow<String?>(null)
    private val isProcessing = MutableStateFlow(false)
    private val pendingDraft = MutableStateFlow<PendingStickerDraft?>(null)
    private val previewingSticker = MutableStateFlow<StickerEntity?>(null)
    private val developerInput = MutableStateFlow("")
    private val snackbarMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<StickerUiState> = combine(
        repository.packsWithStickers,
        repository.developerMessages,
        themePreferences.themeMode,
        selectedPackId,
        combine(isProcessing, pendingDraft, previewingSticker, developerInput, snackbarMessage) {
            proc, draft, preview, devMsg, snack ->
            FiveTuple(proc, draft, preview, devMsg, snack)
        }
    ) { packs, messages, theme, selPackId, extras ->
        val resolvedPackId = if (selPackId != null && packs.any { it.pack.id == selPackId }) {
            selPackId
        } else {
            packs.firstOrNull()?.pack?.id
        }
        StickerUiState(
            packs = packs,
            selectedPackId = resolvedPackId,
            developerMessages = messages,
            themeMode = theme,
            isProcessingSticker = extras.first,
            pendingDraft = extras.second,
            previewingSticker = extras.third,
            developerMessageInput = extras.fourth,
            snackbarMessage = extras.fifth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StickerUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialData()
        }
    }

    fun selectPack(packId: String) {
        selectedPackId.value = packId
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
        }
    }

    fun createNewPack(name: String) {
        viewModelScope.launch {
            val newId = repository.createPack(name)
            selectedPackId.value = newId
            snackbarMessage.value = "تم إنشاء حزمة «${name.trim().ifEmpty { "حزمة جديدة" }}» بنجاح"
        }
    }

    fun renamePack(packId: String, newName: String) {
        viewModelScope.launch {
            repository.renamePack(packId, newName)
            snackbarMessage.value = "تم تعديل اسم الحزمة"
        }
    }

    fun deletePack(packId: String) {
        viewModelScope.launch {
            repository.deletePack(packId)
            repository.ensureInitialData()
            snackbarMessage.value = "تم حذف الحزمة"
        }
    }

    fun openDraftEditor(uri: Uri, type: StickerType) {
        val activeCount = uiState.value.activePack?.stickers?.size ?: 0
        if (activeCount >= StickerRepository.MAX_STICKERS_PER_PACK) {
            snackbarMessage.value = "وصلت الحزمة للحد الأقصى (30 استيكر). أنشئ حزمة جديدة للإضافة."
            return
        }
        pendingDraft.value = PendingStickerDraft(uri = uri, type = type)
    }

    fun dismissDraftEditor() {
        pendingDraft.value = null
    }

    fun saveDraftSticker(
        cropShape: StickerCropShape,
        captionText: String,
        captionColor: Int,
        emojis: String,
        clipStartMs: Long
    ) {
        val draft = pendingDraft.value ?: return
        val packId = uiState.value.activePack?.pack?.id ?: return
        viewModelScope.launch {
            isProcessing.value = true
            val result = repository.addStickerToPack(
                packId = packId,
                type = draft.type,
                sourceUri = draft.uri,
                cropShape = cropShape,
                captionText = captionText,
                captionColor = captionColor,
                emojis = emojis,
                clipStartMs = clipStartMs
            )
            isProcessing.value = false
            result.onSuccess {
                pendingDraft.value = null
                snackbarMessage.value = "تمت إضافة الاستيكر إلى الحزمة بنجاح!"
            }.onFailure { err ->
                snackbarMessage.value = err.localizedMessage ?: "حدث خطأ أثناء تجهيز الاستيكر"
            }
        }
    }

    fun openStickerPreview(sticker: StickerEntity) {
        previewingSticker.value = sticker
    }

    fun closeStickerPreview() {
        previewingSticker.value = null
    }

    fun deleteSticker(sticker: StickerEntity) {
        viewModelScope.launch {
            repository.deleteSticker(sticker)
            if (previewingSticker.value?.id == sticker.id) {
                previewingSticker.value = null
            }
            snackbarMessage.value = "تم حذف الاستيكر"
        }
    }

    fun updateDeveloperInput(text: String) {
        developerInput.value = text
    }

    fun sendDeveloperMessageInApp(sentViaWhatsApp: Boolean = false) {
        val msg = developerInput.value.trim()
        if (msg.isEmpty()) {
            snackbarMessage.value = "اكتب رسالتك أولاً في الخانة أسفل الزر"
            return
        }
        viewModelScope.launch {
            repository.sendDeveloperMessageInApp(msg, sentViaWhatsApp)
            developerInput.update { "" }
            snackbarMessage.value = if (sentViaWhatsApp) {
                "تم إرسال رسالتك وحفظها في المحادثة"
            } else {
                "تم إرسال رسالتك إلى المطور داخل التطبيق"
            }
        }
    }

    fun showMessage(msg: String) {
        snackbarMessage.value = msg
    }

    fun clearSnackbar() {
        snackbarMessage.value = null
    }

    private data class FiveTuple<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )
}

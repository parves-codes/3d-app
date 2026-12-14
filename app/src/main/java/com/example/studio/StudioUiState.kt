package com.example.studio

import android.graphics.Bitmap
import android.net.Uri
import com.example.face.DetectedFaceData
import com.example.i18n.StudioLanguage
import com.example.render.AnimationParams

sealed interface PendingPortraitSource {
    val label: String
    data class GalleryUri(val uri: Uri, override val label: String) : PendingPortraitSource
    data class StudioSample(val resId: Int, override val label: String) : PendingPortraitSource
}

sealed interface ProcessingState {
    data object Idle : ProcessingState
    data object Loading : ProcessingState
    data class Ready(val faceData: DetectedFaceData) : ProcessingState
    data class Error(val messageKey: ErrorType, val detail: String? = null) : ProcessingState
}

enum class ErrorType {
    NO_FACE_DETECTED,
    IMAGE_LOAD_FAILED
}

data class StudioUiState(
    val language: StudioLanguage = StudioLanguage.ENGLISH,
    val processingState: ProcessingState = ProcessingState.Idle,
    val pendingConsentSource: PendingPortraitSource? = null,
    val pendingPreviewBitmap: Bitmap? = null,
    val animationParams: AnimationParams = AnimationParams()
)

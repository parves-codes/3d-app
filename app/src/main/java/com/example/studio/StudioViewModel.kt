package com.example.studio

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.face.FaceLandmarkAnalyzer
import com.example.face.NoFaceDetectedException
import com.example.i18n.StudioLanguage
import com.example.render.AnimationParams
import com.example.render.FacialAnimationType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val Context.studioDataStore by preferencesDataStore(name = "studio_preferences")
private val LANGUAGE_KEY = stringPreferencesKey("studio_language")
private const val TAG = "StudioViewModel"

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val faceAnalyzer = FaceLandmarkAnalyzer()

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = getApplication<Application>().studioDataStore.data.first()
            val savedCode = prefs[LANGUAGE_KEY]
            val lang = StudioLanguage.entries.firstOrNull { it.code == savedCode }
                ?: StudioLanguage.ENGLISH
            _uiState.update { it.copy(language = lang) }
        }
    }

    fun setLanguage(language: StudioLanguage) {
        _uiState.update { it.copy(language = language) }
        viewModelScope.launch {
            getApplication<Application>().studioDataStore.edit { prefs ->
                prefs[LANGUAGE_KEY] = language.code
            }
        }
    }

    fun requestGalleryPhoto(uri: Uri) {
        prepareConsentForSource(PendingPortraitSource.GalleryUri(uri, "Uploaded Portrait"))
    }

    fun requestSamplePortrait(resId: Int, label: String) {
        prepareConsentForSource(PendingPortraitSource.StudioSample(resId, label))
    }

    private fun prepareConsentForSource(source: PendingPortraitSource) {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val previewBitmap = when (source) {
                    is PendingPortraitSource.GalleryUri -> faceAnalyzer.loadBitmapFromUri(context, source.uri)
                    is PendingPortraitSource.StudioSample -> faceAnalyzer.loadBitmapFromResource(context, source.resId)
                }
                _uiState.update {
                    it.copy(
                        pendingConsentSource = source,
                        pendingPreviewBitmap = previewBitmap
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load selected image", e)
                _uiState.update {
                    it.copy(
                        pendingConsentSource = null,
                        pendingPreviewBitmap = null,
                        processingState = ProcessingState.Error(
                            ErrorType.IMAGE_LOAD_FAILED,
                            e.localizedMessage
                        )
                    )
                }
            }
        }
    }

    fun declineConsent() {
        _uiState.update {
            it.copy(
                pendingConsentSource = null,
                pendingPreviewBitmap = null
            )
        }
    }

    fun acceptConsentAndProcess() {
        val source = _uiState.value.pendingConsentSource ?: return
        val preloadedBitmap = _uiState.value.pendingPreviewBitmap
        _uiState.update {
            it.copy(
                pendingConsentSource = null,
                pendingPreviewBitmap = null,
                processingState = ProcessingState.Loading
            )
        }

        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val bitmap = preloadedBitmap ?: when (source) {
                    is PendingPortraitSource.GalleryUri -> faceAnalyzer.loadBitmapFromUri(context, source.uri)
                    is PendingPortraitSource.StudioSample -> faceAnalyzer.loadBitmapFromResource(context, source.resId)
                }

                val faceData = faceAnalyzer.analyzePortrait(bitmap, source.label)
                _uiState.update {
                    it.copy(
                        processingState = ProcessingState.Ready(faceData),
                        animationParams = AnimationParams(
                            activeAnimation = FacialAnimationType.SMILE,
                            isPlaying = true
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: NoFaceDetectedException) {
                _uiState.update {
                    it.copy(processingState = ProcessingState.Error(ErrorType.NO_FACE_DETECTED))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Portrait processing failed", e)
                _uiState.update {
                    it.copy(
                        processingState = ProcessingState.Error(
                            ErrorType.IMAGE_LOAD_FAILED,
                            e.localizedMessage
                        )
                    )
                }
            }
        }
    }

    fun onAnimationOptionClick(type: FacialAnimationType) {
        _uiState.update { state ->
            val current = state.animationParams
            val next = if (current.activeAnimation == type && current.isPlaying) {
                current.copy(isPlaying = false)
            } else {
                current.copy(activeAnimation = type, isPlaying = true)
            }
            state.copy(animationParams = next)
        }
    }

    fun onViewportDrag(yawDelta: Float, pitchDelta: Float) {
        _uiState.update { state ->
            state.copy(
                animationParams = state.animationParams.copy(
                    userDragYawDeg = (state.animationParams.userDragYawDeg + yawDelta).coerceIn(-8f, 8f),
                    userDragPitchDeg = (state.animationParams.userDragPitchDeg + pitchDelta).coerceIn(-6f, 6f)
                )
            )
        }
    }

    fun onViewportDragEnd() {
        _uiState.update { state ->
            state.copy(
                animationParams = state.animationParams.copy(
                    userDragYawDeg = 0f,
                    userDragPitchDeg = 0f
                )
            )
        }
    }
}

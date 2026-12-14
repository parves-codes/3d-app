package com.example.ui.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.i18n.StudioLanguage
import com.example.i18n.stringsFor
import com.example.studio.ProcessingState
import com.example.studio.StudioViewModel

@Composable
fun StudioScreen(
    studioViewModel: StudioViewModel = viewModel()
) {
    val state by studioViewModel.uiState.collectAsStateWithLifecycle()
    val strings = stringsFor(state.language)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            studioViewModel.requestGalleryPhoto(uri)
        }
    }

    val openPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val portraitReady = state.processingState is ProcessingState.Ready

    Scaffold(
        containerColor = Color(0xFF141C2B),
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF141C2B))
        ) {
            // Minimal floating-style top header for photo upload & EN/বাংলা toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.appTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF283448)
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            StudioLanguage.entries.forEach { lang ->
                                val selected = lang == state.language
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) Color(0xFF4CD938) else Color.Transparent,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { studioViewModel.setLanguage(lang) }
                                        .testTag("lang_${lang.code}_button")
                                ) {
                                    Text(
                                        text = lang.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = openPhotoPicker,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF4CD938),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("upload_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = strings.uploadPhoto,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (portraitReady) strings.changePhoto else strings.uploadPhoto,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }

            // Hero Photorealistic Portrait Viewport
            PreviewWorkspace(
                strings = strings,
                processingState = state.processingState,
                animationParams = state.animationParams,
                onUploadClick = openPhotoPicker,
                onSampleSelected = studioViewModel::requestSamplePortrait,
                onDragDelta = studioViewModel::onViewportDrag,
                onDragEnd = studioViewModel::onViewportDragEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )

            // Curved Bottom "Animations" 3x3 Grid Deck (and no other options)
            AnimationsGridPanel(
                strings = strings,
                params = state.animationParams,
                enabled = portraitReady,
                onAnimationClick = studioViewModel::onAnimationOptionClick
            )
        }
    }

    if (state.pendingConsentSource != null) {
        ConsentDialog(
            strings = strings,
            previewBitmap = state.pendingPreviewBitmap,
            onAccept = studioViewModel::acceptConsentAndProcess,
            onDecline = studioViewModel::declineConsent
        )
    }
}

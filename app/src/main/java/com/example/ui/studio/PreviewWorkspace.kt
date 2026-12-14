package com.example.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.i18n.StudioStrings
import com.example.render.AnimationParams
import com.example.render.PortraitGLSurfaceView
import com.example.studio.ErrorType
import com.example.studio.ProcessingState
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StudioBlack
import com.example.ui.theme.StudioNavyDeep
import com.example.ui.theme.StudioNavySurface
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PreviewWorkspace(
    strings: StudioStrings,
    processingState: ProcessingState,
    animationParams: AnimationParams,
    onUploadClick: () -> Unit,
    onSampleSelected: (resId: Int, label: String) -> Unit,
    onDragDelta: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF141C2B)),
        contentAlignment = Alignment.Center
    ) {
        when (processingState) {
            ProcessingState.Idle -> {
                EmptyPortraitSelector(
                    strings = strings,
                    onUploadClick = onUploadClick,
                    onSampleSelected = onSampleSelected
                )
            }

            ProcessingState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = NeonCyan, strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = strings.statusDetecting,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            is ProcessingState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = ErrorCoral,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (processingState.messageKey == ErrorType.NO_FACE_DETECTED) {
                            strings.noFaceError
                        } else {
                            processingState.detail ?: strings.loadError
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    SampleAndUploadRow(
                        strings = strings,
                        onUploadClick = onUploadClick,
                        onSampleSelected = onSampleSelected
                    )
                }
            }

            is ProcessingState.Ready -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    PortraitGLSurfaceView(
                        faceData = processingState.faceData,
                        animationParams = animationParams,
                        onDragDelta = onDragDelta,
                        onDragEnd = onDragEnd,
                        onFpsMeasured = {},
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("animated_portrait_viewport")
                    )

                    // Subtle, non-intrusive disclosure chip distinguishing photo animation from live camera
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.48f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VideocamOff,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = strings.notLiveCameraBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPortraitSelector(
    strings: StudioStrings,
    onUploadClick: () -> Unit,
    onSampleSelected: (Int, String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = strings.noPortraitLoadedTitle,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = strings.noPortraitLoadedBody,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SampleCard(
                drawableRes = R.drawable.img_sample_woman,
                label = strings.sampleWoman,
                onClick = { onSampleSelected(R.drawable.img_sample_woman, strings.sampleWoman) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("sample_woman_card")
            )
            SampleCard(
                drawableRes = R.drawable.img_sample_man,
                label = strings.sampleMan,
                onClick = { onSampleSelected(R.drawable.img_sample_man, strings.sampleMan) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("sample_man_card")
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onUploadClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF4CD938),
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("empty_upload_button")
        ) {
            Icon(
                imageVector = Icons.Filled.AddPhotoAlternate,
                contentDescription = strings.uploadPhoto,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = strings.uploadPhoto,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun SampleCard(
    drawableRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = StudioNavyDeep,
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.95f)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun SampleAndUploadRow(
    strings: StudioStrings,
    onUploadClick: () -> Unit,
    onSampleSelected: (Int, String) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onUploadClick,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF4CD938),
                contentColor = Color.White
            ),
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Text(strings.uploadPhoto, style = MaterialTheme.typography.labelMedium)
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = StudioNavySurface,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSampleSelected(R.drawable.img_sample_woman, strings.sampleWoman) }
        ) {
            Text(
                text = strings.sampleWoman,
                color = TextPrimary,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = StudioNavySurface,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSampleSelected(R.drawable.img_sample_man, strings.sampleMan) }
        ) {
            Text(
                text = strings.sampleMan,
                color = TextPrimary,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
            )
        }
    }
}

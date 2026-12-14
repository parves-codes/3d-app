package com.example.ui.studio

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.StudioStrings
import com.example.render.AnimationParams
import com.example.render.FacialAnimationType

private val PanelSlateNavy = Color(0xFF39465B)
private val PanelDivider = Color(0x4DFFFFFF)
private val GreenPlayCircle = Color(0xFF4CD938)
private val GreenActiveRing = Color(0xFF8CFF7A)

@Composable
fun AnimationsGridPanel(
    strings: StudioStrings,
    params: AnimationParams,
    enabled: Boolean,
    onAnimationClick: (FacialAnimationType) -> Unit,
    modifier: Modifier = Modifier
) {
    val orderedRows = listOf(
        listOf(
            FacialAnimationType.SMILE,
            FacialAnimationType.PUFF,
            FacialAnimationType.DISTRUST
        ),
        listOf(
            FacialAnimationType.BLINK,
            FacialAnimationType.YAWNING,
            FacialAnimationType.CHEWING
        ),
        listOf(
            FacialAnimationType.KISS,
            FacialAnimationType.FEAR,
            FacialAnimationType.MOUTH_LEFT_RIGHT
        )
    )

    Box(modifier = modifier.fillMaxWidth()) {
        // Curved wave header silhouette matching the clean dark slate studio deck
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
        ) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(0f, h * 0.45f)
                cubicTo(
                    w * 0.16f, 0f,
                    w * 0.34f, h * 0.95f,
                    w * 0.54f, h * 0.65f
                )
                cubicTo(
                    w * 0.74f, h * 0.32f,
                    w * 0.88f, h * 0.12f,
                    w, h * 0.40f
                )
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path = path, color = PanelSlateNavy)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp)
                .background(PanelSlateNavy)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = strings.animationsHeading,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White
            )

            Spacer(modifier = Modifier.height(8.dp))

            HorizontalDivider(
                thickness = 1.dp,
                color = PanelDivider
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                orderedRows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowItems.forEach { animType ->
                            val isActive = enabled &&
                                params.isPlaying &&
                                params.activeAnimation == animType
                            AnimationGridItem(
                                label = strings.animationLabel(animType),
                                isActive = isActive,
                                enabled = enabled,
                                onClick = { onAnimationClick(animType) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("anim_btn_${animType.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AnimationGridItem(
    label: String,
    isActive: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val circleColor by animateColorAsState(
        targetValue = when {
            !enabled -> GreenPlayCircle.copy(alpha = 0.38f)
            isActive -> GreenActiveRing
            else -> GreenPlayCircle
        },
        label = "animCircleColor"
    )

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = circleColor,
            border = if (isActive) BorderStroke(2.dp, Color.White) else null,
            shadowElevation = if (isActive) 6.dp else 1.dp
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.45f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

package com.example.render

enum class FacialAnimationType {
    SMILE,
    PUFF,
    DISTRUST,
    BLINK,
    YAWNING,
    CHEWING,
    KISS,
    FEAR,
    MOUTH_LEFT_RIGHT
}

data class AnimationParams(
    val activeAnimation: FacialAnimationType? = FacialAnimationType.SMILE,
    val isPlaying: Boolean = true,
    val userDragYawDeg: Float = 0f,
    val userDragPitchDeg: Float = 0f
)

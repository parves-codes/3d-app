package com.example.face

import android.graphics.Bitmap
import android.graphics.RectF

data class FacePoint3D(
    val x: Float,
    val y: Float,
    val z: Float
)

data class FaceContourSet(
    val faceOval: List<FacePoint3D>,
    val leftEye: List<FacePoint3D>,
    val rightEye: List<FacePoint3D>,
    val leftEyebrow: List<FacePoint3D>,
    val rightEyebrow: List<FacePoint3D>,
    val noseBridge: List<FacePoint3D>,
    val upperLipTop: List<FacePoint3D>,
    val upperLipBottom: List<FacePoint3D>,
    val lowerLipTop: List<FacePoint3D>,
    val lowerLipBottom: List<FacePoint3D>,
    val leftEyeCenter: FacePoint3D,
    val rightEyeCenter: FacePoint3D,
    val mouthLeft: FacePoint3D,
    val mouthRight: FacePoint3D,
    val mouthCenter: FacePoint3D,
    val noseTip: FacePoint3D,
    val faceCenter: FacePoint3D,
    val faceRadiusX: Float,
    val faceRadiusY: Float
)

data class FacialStructureMetrics(
    val landmarkCount: Int,
    val triangleCount: Int,
    val eyeSymmetryPercent: Int,
    val interPupillaryRatio: Float,
    val lipWidthRatio: Float,
    val noseLengthRatio: Float,
    val estimatedYawDeg: Float,
    val estimatedPitchDeg: Float,
    val estimatedRollDeg: Float,
    val depthRangeNormalized: Float,
    val baselineSmileProb: Float
)

data class DetectedFaceData(
    val sourceLabel: String,
    val bitmap: Bitmap,
    val meshPoints: List<FacePoint3D>,
    val triangleIndices: List<Int>,
    val contours: FaceContourSet,
    val metrics: FacialStructureMetrics,
    val boundingBoxNormalized: RectF
)

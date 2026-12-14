package com.example.face

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.facemesh.FaceMesh
import com.google.mlkit.vision.facemesh.FaceMeshDetection
import com.google.mlkit.vision.facemesh.FaceMeshDetectorOptions
import com.google.mlkit.vision.facemesh.FaceMeshPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

class NoFaceDetectedException : Exception("No human face detected in the selected portrait.")

class FaceLandmarkAnalyzer {

    private val meshDetector by lazy {
        FaceMeshDetection.getClient(
            FaceMeshDetectorOptions.Builder()
                .setUseCase(FaceMeshDetectorOptions.FACE_MESH)
                .build()
        )
    }

    private val faceDetector by lazy {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .build()
        )
    }

    suspend fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: error("Unable to open image stream")
        }
        scaleBitmapSafely(raw, maxDim = 1024)
    }

    suspend fun loadBitmapFromResource(context: Context, resId: Int): Bitmap =
        withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeResource(context.resources, resId, opts)
            scaleBitmapSafely(raw, maxDim = 1024)
        }

    private fun scaleBitmapSafely(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val scale = if (w > maxDim || h > maxDim) {
            maxDim.toFloat() / max(w, h).toFloat()
        } else {
            1f
        }
        val targetW = max(2, (w * scale).toInt())
        val targetH = max(2, (h * scale).toInt())
        val argb = if (source.config != Bitmap.Config.ARGB_8888) {
            source.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            source
        }
        return if (targetW != w || targetH != h) {
            Bitmap.createScaledBitmap(argb, targetW, targetH, true)
        } else {
            argb
        }
    }

    suspend fun analyzePortrait(
        bitmap: Bitmap,
        sourceLabel: String
    ): DetectedFaceData = withContext(Dispatchers.Default) {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val w = bitmap.width.toFloat().coerceAtLeast(1f)
        val h = bitmap.height.toFloat().coerceAtLeast(1f)
        val normScale = max(w, h)

        val (meshes, faces) = coroutineScope {
            val meshTask = async { meshDetector.process(inputImage).await() }
            val faceTask = async { faceDetector.process(inputImage).await() }
            meshTask.await() to faceTask.await()
        }

        val mesh = meshes.firstOrNull() ?: throw NoFaceDetectedException()
        val face = faces.firstOrNull()

        val rawPoints = mesh.allPoints
        if (rawPoints.isEmpty()) throw NoFaceDetectedException()

        val minZ = rawPoints.minOf { it.position.z }
        val maxZ = rawPoints.maxOf { it.position.z }
        val zSpan = (maxZ - minZ).coerceAtLeast(1f)

        fun FaceMeshPoint.toNormalized(): FacePoint3D {
            val nx = (position.x / w).coerceIn(0f, 1f)
            val ny = (position.y / h).coerceIn(0f, 1f)
            // ML Kit z is negative toward the camera; invert so closer features (nose tip) have higher +z
            val nz = ((maxZ - position.z) / normScale).coerceIn(0f, 0.35f)
            return FacePoint3D(nx, ny, nz)
        }

        val normalizedPoints = rawPoints.map { it.toNormalized() }

        // Map each FaceMeshPoint index for fast triangle index extraction
        val indexMap = HashMap<Int, Int>(rawPoints.size)
        rawPoints.forEachIndexed { idx, pt -> indexMap[pt.index] = idx }

        val triangleIndices = ArrayList<Int>(mesh.allTriangles.size * 3)
        for (tri in mesh.allTriangles) {
            val verts = tri.allPoints
            if (verts.size == 3) {
                val i0 = indexMap[verts[0].index]
                val i1 = indexMap[verts[1].index]
                val i2 = indexMap[verts[2].index]
                if (i0 != null && i1 != null && i2 != null) {
                    triangleIndices.add(i0)
                    triangleIndices.add(i1)
                    triangleIndices.add(i2)
                }
            }
        }

        fun contourPoints(type: Int): List<FacePoint3D> =
            mesh.getPoints(type).map { it.toNormalized() }

        val faceOval = contourPoints(FaceMesh.FACE_OVAL)
        val leftEye = contourPoints(FaceMesh.LEFT_EYE)
        val rightEye = contourPoints(FaceMesh.RIGHT_EYE)
        val leftBrow = (contourPoints(FaceMesh.LEFT_EYEBROW_TOP) + contourPoints(FaceMesh.LEFT_EYEBROW_BOTTOM))
        val rightBrow = (contourPoints(FaceMesh.RIGHT_EYEBROW_TOP) + contourPoints(FaceMesh.RIGHT_EYEBROW_BOTTOM))
        val noseBridge = contourPoints(FaceMesh.NOSE_BRIDGE)
        val upperLipTop = contourPoints(FaceMesh.UPPER_LIP_TOP)
        val upperLipBottom = contourPoints(FaceMesh.UPPER_LIP_BOTTOM)
        val lowerLipTop = contourPoints(FaceMesh.LOWER_LIP_TOP)
        val lowerLipBottom = contourPoints(FaceMesh.LOWER_LIP_BOTTOM)

        val bbox = mesh.boundingBox
        val normBox = RectF(
            (bbox.left / w).coerceIn(0f, 1f),
            (bbox.top / h).coerceIn(0f, 1f),
            (bbox.right / w).coerceIn(0f, 1f),
            (bbox.bottom / h).coerceIn(0f, 1f)
        )

        val leftEyeCenter = centroid(leftEye) ?: FacePoint3D(
            normBox.left + normBox.width() * 0.34f,
            normBox.top + normBox.height() * 0.38f,
            0.08f
        )
        val rightEyeCenter = centroid(rightEye) ?: FacePoint3D(
            normBox.left + normBox.width() * 0.66f,
            normBox.top + normBox.height() * 0.38f,
            0.08f
        )

        val allLipPts = upperLipTop + upperLipBottom + lowerLipTop + lowerLipBottom
        val mouthLeft = allLipPts.minByOrNull { it.x } ?: FacePoint3D(
            normBox.left + normBox.width() * 0.35f,
            normBox.top + normBox.height() * 0.72f,
            0.07f
        )
        val mouthRight = allLipPts.maxByOrNull { it.x } ?: FacePoint3D(
            normBox.left + normBox.width() * 0.65f,
            normBox.top + normBox.height() * 0.72f,
            0.07f
        )
        val mouthCenter = centroid(allLipPts) ?: FacePoint3D(
            (mouthLeft.x + mouthRight.x) * 0.5f,
            (mouthLeft.y + mouthRight.y) * 0.5f,
            0.07f
        )

        val noseTip = noseBridge.maxByOrNull { it.z } ?: FacePoint3D(
            normBox.centerX(),
            normBox.top + normBox.height() * 0.56f,
            0.14f
        )

        val faceCenter = centroid(faceOval) ?: FacePoint3D(
            normBox.centerX(),
            normBox.centerY(),
            0.06f
        )
        val faceRadiusX = (normBox.width() * 0.5f).coerceAtLeast(0.08f)
        val faceRadiusY = (normBox.height() * 0.5f).coerceAtLeast(0.10f)

        val contours = FaceContourSet(
            faceOval = faceOval,
            leftEye = leftEye,
            rightEye = rightEye,
            leftEyebrow = leftBrow,
            rightEyebrow = rightBrow,
            noseBridge = noseBridge,
            upperLipTop = upperLipTop,
            upperLipBottom = upperLipBottom,
            lowerLipTop = lowerLipTop,
            lowerLipBottom = lowerLipBottom,
            leftEyeCenter = leftEyeCenter,
            rightEyeCenter = rightEyeCenter,
            mouthLeft = mouthLeft,
            mouthRight = mouthRight,
            mouthCenter = mouthCenter,
            noseTip = noseTip,
            faceCenter = faceCenter,
            faceRadiusX = faceRadiusX,
            faceRadiusY = faceRadiusY
        )

        val leftEyeWidth = spanX(leftEye).coerceAtLeast(0.02f)
        val rightEyeWidth = spanX(rightEye).coerceAtLeast(0.02f)
        val eyeSymmetry = (min(leftEyeWidth, rightEyeWidth) / max(leftEyeWidth, rightEyeWidth) * 100f)
            .toInt()
            .coerceIn(70, 100)

        val ipd = hypot(rightEyeCenter.x - leftEyeCenter.x, rightEyeCenter.y - leftEyeCenter.y)
        val interPupillaryRatio = (ipd / (faceRadiusX * 2f)).coerceIn(0.2f, 0.8f)

        val lipWidth = hypot(mouthRight.x - mouthLeft.x, mouthRight.y - mouthLeft.y)
        val lipWidthRatio = (lipWidth / (faceRadiusX * 2f)).coerceIn(0.2f, 0.7f)

        val noseTopY = noseBridge.minOfOrNull { it.y } ?: leftEyeCenter.y
        val noseBottomY = noseBridge.maxOfOrNull { it.y } ?: noseTip.y
        val noseLengthRatio = (abs(noseBottomY - noseTopY) / (faceRadiusY * 2f)).coerceIn(0.15f, 0.55f)

        val metrics = FacialStructureMetrics(
            landmarkCount = normalizedPoints.size,
            triangleCount = triangleIndices.size / 3,
            eyeSymmetryPercent = eyeSymmetry,
            interPupillaryRatio = interPupillaryRatio,
            lipWidthRatio = lipWidthRatio,
            noseLengthRatio = noseLengthRatio,
            estimatedYawDeg = face?.headEulerAngleY ?: 0f,
            estimatedPitchDeg = face?.headEulerAngleX ?: 0f,
            estimatedRollDeg = face?.headEulerAngleZ ?: 0f,
            depthRangeNormalized = (zSpan / normScale).coerceIn(0.01f, 0.4f),
            baselineSmileProb = face?.smilingProbability?.takeIf { it >= 0f } ?: 0.1f
        )

        DetectedFaceData(
            sourceLabel = sourceLabel,
            bitmap = bitmap,
            meshPoints = normalizedPoints,
            triangleIndices = triangleIndices,
            contours = contours,
            metrics = metrics,
            boundingBoxNormalized = normBox
        )
    }

    private fun centroid(points: List<FacePoint3D>): FacePoint3D? {
        if (points.isEmpty()) return null
        var sx = 0f
        var sy = 0f
        var sz = 0f
        for (p in points) {
            sx += p.x
            sy += p.y
            sz += p.z
        }
        val n = points.size.toFloat()
        return FacePoint3D(sx / n, sy / n, sz / n)
    }

    private fun spanX(points: List<FacePoint3D>): Float {
        if (points.isEmpty()) return 0f
        return points.maxOf { it.x } - points.minOf { it.x }
    }
}

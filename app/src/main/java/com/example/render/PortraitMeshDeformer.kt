package com.example.render

import com.example.face.DetectedFaceData
import com.example.face.FacePoint3D
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Photorealistic 72x72 landmark-calibrated facial deformer.
 * Smoothly drives Smile, Puff, Distrust, Blink, Yawning, Chewing, Kiss, Fear, and Mouth Left/Right
 * with zero per-frame allocations and natural photographic texture preservation.
 */
class PortraitMeshDeformer(val faceData: DetectedFaceData) {

    companion object {
        const val GRID_SIZE = 72
        const val FLOATS_PER_VERTEX = 7 // x, y, z, u, v, lidShade, mouthCavityShade
    }

    val imageAspect: Float =
        faceData.bitmap.width.toFloat() / faceData.bitmap.height.toFloat().coerceAtLeast(1f)

    val vertexCount: Int = (GRID_SIZE + 1) * (GRID_SIZE + 1)
    val indexCount: Int = GRID_SIZE * GRID_SIZE * 6

    val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(vertexCount * FLOATS_PER_VERTEX * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    val indexBuffer: ShortBuffer = ByteBuffer
        .allocateDirect(indexCount * 2)
        .order(ByteOrder.nativeOrder())
        .asShortBuffer()

    private val restX = FloatArray(vertexCount)
    private val restY = FloatArray(vertexCount)
    private val restZ = FloatArray(vertexCount)
    private val restU = FloatArray(vertexCount)
    private val restV = FloatArray(vertexCount)

    private val headWeight = FloatArray(vertexCount)
    private val leftUpperLidW = FloatArray(vertexCount)
    private val leftLowerLidW = FloatArray(vertexCount)
    private val rightUpperLidW = FloatArray(vertexCount)
    private val rightLowerLidW = FloatArray(vertexCount)
    private val leftCornerW = FloatArray(vertexCount)
    private val rightCornerW = FloatArray(vertexCount)
    private val upperLipW = FloatArray(vertexCount)
    private val lowerLipW = FloatArray(vertexCount)
    private val mouthAllW = FloatArray(vertexCount)
    private val innerMouthW = FloatArray(vertexCount)
    private val jawW = FloatArray(vertexCount)
    private val leftCheekW = FloatArray(vertexCount)
    private val rightCheekW = FloatArray(vertexCount)
    private val leftBrowW = FloatArray(vertexCount)
    private val rightBrowW = FloatArray(vertexCount)

    private val pivotX: Float
    private val pivotY: Float
    private val pivotZ: Float = -0.10f

    private val leftEyeHalfH: Float
    private val rightEyeHalfH: Float
    private val faceWorldW: Float
    private val faceWorldH: Float
    private val mouthCenterWorldX: Float
    private val mouthCenterWorldY: Float

    // Smooth expression envelope [0..1] for each animation for organic transitions
    private val exprWeight = FloatArray(FacialAnimationType.entries.size)
    private var activeTimeSec = 0f
    private var ambientBlinkTimer = 1.2f

    init {
        val c = faceData.contours
        pivotX = (c.faceCenter.x - 0.5f) * imageAspect
        pivotY = 0.5f - c.faceCenter.y
        faceWorldW = (c.faceRadiusX * 2f) * imageAspect
        faceWorldH = c.faceRadiusY * 2f
        mouthCenterWorldX = toWorldX(c.mouthCenter.x)
        mouthCenterWorldY = toWorldY(c.mouthCenter.y)

        leftEyeHalfH = computeEyeHalfHeight(c.leftEye).coerceAtLeast(0.011f)
        rightEyeHalfH = computeEyeHalfHeight(c.rightEye).coerceAtLeast(0.011f)

        buildGridAndWeights()
        buildIndexBuffers()
        update(0f, 0f, AnimationParams(activeAnimation = null, isPlaying = false))
    }

    private fun toWorldX(nx: Float): Float = (nx - 0.5f) * imageAspect
    private fun toWorldY(ny: Float): Float = 0.5f - ny

    private fun computeEyeHalfHeight(eyePts: List<FacePoint3D>): Float {
        if (eyePts.isEmpty()) return 0.015f
        return ((eyePts.maxOf { it.y } - eyePts.minOf { it.y }) * 0.52f)
    }

    private fun buildGridAndWeights() {
        val c = faceData.contours
        val meshPts = faceData.meshPoints
        val fcX = c.faceCenter.x
        val fcY = c.faceCenter.y
        val rx = c.faceRadiusX.coerceAtLeast(0.08f)
        val ry = c.faceRadiusY.coerceAtLeast(0.10f)

        val lEyeX = c.leftEyeCenter.x
        val lEyeY = c.leftEyeCenter.y
        val lEyeRx = ((c.leftEye.maxOfOrNull { it.x } ?: lEyeX) - (c.leftEye.minOfOrNull { it.x } ?: lEyeX))
            .coerceAtLeast(rx * 0.28f) * 0.68f
        val lEyeRy = leftEyeHalfH * 1.48f

        val rEyeX = c.rightEyeCenter.x
        val rEyeY = c.rightEyeCenter.y
        val rEyeRx = ((c.rightEye.maxOfOrNull { it.x } ?: rEyeX) - (c.rightEye.minOfOrNull { it.x } ?: rEyeX))
            .coerceAtLeast(rx * 0.28f) * 0.68f
        val rEyeRy = rightEyeHalfH * 1.48f

        val mLeftX = c.mouthLeft.x
        val mLeftY = c.mouthLeft.y
        val mRightX = c.mouthRight.x
        val mRightY = c.mouthRight.y
        val mCenterX = c.mouthCenter.x
        val mCenterY = c.mouthCenter.y
        val mouthHalfW = (hypot(mRightX - mLeftX, mRightY - mLeftY) * 0.5f).coerceAtLeast(rx * 0.22f)
        val lipThickness = (ry * 0.11f).coerceAtLeast(0.015f)

        val lCheekX = fcX - rx * 0.48f
        val lCheekY = fcY + ry * 0.24f
        val rCheekX = fcX + rx * 0.48f
        val rCheekY = fcY + ry * 0.24f

        val lBrowCenter = averagePoint(c.leftEyebrow) ?: FacePoint3D(lEyeX, lEyeY - ry * 0.19f, 0.08f)
        val rBrowCenter = averagePoint(c.rightEyebrow) ?: FacePoint3D(rEyeX, rEyeY - ry * 0.19f, 0.08f)

        var idx = 0
        for (row in 0..GRID_SIZE) {
            val v = row.toFloat() / GRID_SIZE.toFloat()
            for (col in 0..GRID_SIZE) {
                val u = col.toFloat() / GRID_SIZE.toFloat()
                restU[idx] = u
                restV[idx] = v
                restX[idx] = toWorldX(u)
                restY[idx] = toWorldY(v)

                val isBorder = (row == 0 || row == GRID_SIZE || col == 0 || col == GRID_SIZE)
                if (isBorder) {
                    restZ[idx] = 0f
                    headWeight[idx] = 0f
                } else {
                    val dx = (u - fcX) / (rx * 1.38f)
                    val dy = (v - (fcY - ry * 0.10f)) / (ry * 1.46f)
                    val dHead = hypot(dx, dy)

                    val hw = smoothStep(1.58f, 0.48f, dHead)
                    headWeight[idx] = hw

                    val faceDist = hypot((u - fcX) / rx, (v - fcY) / ry)
                    val sampledZ = if (faceDist < 1.35f) {
                        interpolateLandmarkDepth(u, v, meshPts)
                    } else {
                        0f
                    }
                    val domeZ = 0.07f * exp(-dHead * dHead * 1.3f)
                    val faceBlend = smoothStep(1.35f, 0.85f, faceDist)
                    restZ[idx] = (sampledZ * 1.15f * faceBlend + domeZ * (1f - faceBlend * 0.4f)) * hw

                    // Left Eye Lids
                    val dl = hypot((u - lEyeX) / lEyeRx, (v - lEyeY) / lEyeRy)
                    if (dl < 1.65f) {
                        val f = exp(-dl * dl * 1.65f)
                        if (v <= lEyeY + lEyeRy * 0.14f) leftUpperLidW[idx] = f
                        if (v >= lEyeY - lEyeRy * 0.14f) leftLowerLidW[idx] = f * 0.85f
                    }

                    // Right Eye Lids
                    val dr = hypot((u - rEyeX) / rEyeRx, (v - rEyeY) / rEyeRy)
                    if (dr < 1.65f) {
                        val f = exp(-dr * dr * 1.65f)
                        if (v <= rEyeY + rEyeRy * 0.14f) rightUpperLidW[idx] = f
                        if (v >= rEyeY - rEyeRy * 0.14f) rightLowerLidW[idx] = f * 0.85f
                    }

                    // Mouth corners & lip zones
                    val dML = hypot(u - mLeftX, v - mLeftY) / (mouthHalfW * 0.92f)
                    leftCornerW[idx] = exp(-dML * dML * 2.0f)

                    val dMR = hypot(u - mRightX, v - mRightY) / (mouthHalfW * 0.92f)
                    rightCornerW[idx] = exp(-dMR * dMR * 2.0f)

                    val dMouth = hypot((u - mCenterX) / (mouthHalfW * 1.35f), (v - mCenterY) / (lipThickness * 1.6f))
                    mouthAllW[idx] = exp(-dMouth * dMouth * 1.8f)

                    if (dMouth < 1.7f) {
                        val lf = exp(-dMouth * dMouth * 1.9f)
                        if (v <= mCenterY + lipThickness * 0.15f) {
                            upperLipW[idx] = lf
                        }
                        if (v >= mCenterY - lipThickness * 0.15f) {
                            lowerLipW[idx] = lf
                        }
                    }

                    // Inner mouth cavity mask for realistic open-mouth Yawn / Fear
                    val dInner = hypot((u - mCenterX) / (mouthHalfW * 0.82f), (v - mCenterY) / (lipThickness * 0.72f))
                    if (dInner < 1.3f) {
                        innerMouthW[idx] = exp(-dInner * dInner * 2.4f)
                    }

                    // Jaw / lower face (chin + lower lip)
                    val dJaw = hypot((u - mCenterX) / (rx * 0.72f), (v - (mCenterY + ry * 0.18f)) / (ry * 0.42f))
                    if (v >= mCenterY - lipThickness * 0.3f) {
                        jawW[idx] = exp(-dJaw * dJaw * 1.7f) * hw
                    }

                    // Left & Right cheeks
                    val dLC = hypot((u - lCheekX) / (rx * 0.46f), (v - lCheekY) / (ry * 0.36f))
                    leftCheekW[idx] = exp(-dLC * dLC * 1.85f)

                    val dRC = hypot((u - rCheekX) / (rx * 0.46f), (v - rCheekY) / (ry * 0.36f))
                    rightCheekW[idx] = exp(-dRC * dRC * 1.85f)

                    // Left & Right eyebrows
                    val dLB = hypot((u - lBrowCenter.x) / (rx * 0.40f), (v - lBrowCenter.y) / (ry * 0.20f))
                    leftBrowW[idx] = exp(-dLB * dLB * 2.0f)

                    val dRB = hypot((u - rBrowCenter.x) / (rx * 0.40f), (v - rBrowCenter.y) / (ry * 0.20f))
                    rightBrowW[idx] = exp(-dRB * dRB * 2.0f)
                }
                idx++
            }
        }
    }

    private fun interpolateLandmarkDepth(u: Float, v: Float, pts: List<FacePoint3D>): Float {
        if (pts.isEmpty()) return 0.05f
        var sumW = 0f
        var sumZ = 0f
        var i = 0
        while (i < pts.size) {
            val p = pts[i]
            val dx = u - p.x
            val dy = v - p.y
            val distSq = dx * dx + dy * dy + 0.0004f
            val w = 1f / (distSq * distSq)
            sumW += w
            sumZ += w * p.z
            i += 2
        }
        return if (sumW > 0f) (sumZ / sumW) else 0.05f
    }

    private fun buildIndexBuffers() {
        indexBuffer.clear()
        val stride = GRID_SIZE + 1
        for (row in 0 until GRID_SIZE) {
            for (col in 0 until GRID_SIZE) {
                val tl = (row * stride + col).toShort()
                val tr = (tl + 1).toShort()
                val bl = ((row + 1) * stride + col).toShort()
                val br = (bl + 1).toShort()
                indexBuffer.put(tl); indexBuffer.put(bl); indexBuffer.put(tr)
                indexBuffer.put(tr); indexBuffer.put(bl); indexBuffer.put(br)
            }
        }
        indexBuffer.flip()
    }

    fun update(deltaSec: Float, totalTimeSec: Float, params: AnimationParams) {
        val dt = deltaSec.coerceIn(0f, 0.05f)
        val active = if (params.isPlaying) params.activeAnimation else null

        if (params.isPlaying && active != null) {
            activeTimeSec += dt
        }

        // Smooth blend weights for all 9 expressions so switching is organic and realistic
        val blendSpeed = dt * 6.0f
        for (type in FacialAnimationType.entries) {
            val target = if (active == type) 1f else 0f
            val cur = exprWeight[type.ordinal]
            exprWeight[type.ordinal] = cur + (target - cur) * blendSpeed.coerceIn(0f, 1f)
        }

        // Ambient micro-life (natural subtle breathing & periodic realistic blinks even during other expressions)
        ambientBlinkTimer += dt
        val ambientInterval = 3.8f
        if (ambientBlinkTimer > ambientInterval) ambientBlinkTimer %= ambientInterval
        val ambientBlink = if (params.isPlaying && ambientBlinkTimer < 0.22f) {
            asymmetricBlinkCurve(ambientBlinkTimer / 0.22f)
        } else {
            0f
        }

        val t = activeTimeSec

        // 1. SMILE: natural warm smile with Duchenne cheek lift & gentle pulse
        val wSmile = exprWeight[FacialAnimationType.SMILE.ordinal] * (0.85f + 0.15f * sin(t * 1.4f))

        // 2. PUFF: cheeks inflate outward smoothly + lips press together
        val puffWave = 0.5f - 0.5f * cos(t * 2.1f)
        val wPuff = exprWeight[FacialAnimationType.PUFF.ordinal] * puffWave

        // 3. DISTRUST: asymmetrical eyebrow furrow/squint + skeptical lip shift
        val distrustWave = 0.65f + 0.35f * sin(t * 1.8f)
        val wDistrust = exprWeight[FacialAnimationType.DISTRUST.ordinal] * distrustWave

        // 4. BLINK: rhythmic natural double-or-single eye blink
        val blinkCycle = (t * 0.78f) % 1.0f
        val activeBlink = if (blinkCycle < 0.26f) asymmetricBlinkCurve(blinkCycle / 0.26f) else 0f
        val blinkFactor = max(
            ambientBlink * (1f - exprWeight[FacialAnimationType.FEAR.ordinal]),
            exprWeight[FacialAnimationType.BLINK.ordinal] * activeBlink
        ).coerceIn(0f, 1f)

        // 5. YAWNING: slow deep yawn cycle (open -> hold -> close) with eye squint
        val yawnPhase = (t * 0.34f) % 1.0f
        val yawnCurve = sin(yawnPhase * PI.toFloat()).pow(1.6f)
        val wYawn = exprWeight[FacialAnimationType.YAWNING.ordinal] * yawnCurve

        // 6. CHEWING: natural rhythmic jaw vertical & slight lateral chewing motion
        val chewVert = 0.5f - 0.5f * cos(t * 5.8f)
        val chewLat = sin(t * 2.9f)
        val wChew = exprWeight[FacialAnimationType.CHEWING.ordinal]

        // 7. KISS: puckered lips narrowing inward & protruding slightly
        val kissWave = 0.5f - 0.5f * cos(t * 2.4f)
        val wKiss = exprWeight[FacialAnimationType.KISS.ordinal] * kissWave

        // 8. FEAR: raised brows, wide eyes, slightly dropped open mouth + subtle head recoil
        val fearPulse = 0.80f + 0.20f * sin(t * 5.2f)
        val wFear = exprWeight[FacialAnimationType.FEAR.ordinal] * fearPulse

        // 9. MOUTH LEFT RIGHT: smooth alternating mouth shift left & right
        val mouthLRWave = sin(t * 3.1f)
        val wMouthLR = exprWeight[FacialAnimationType.MOUTH_LEFT_RIGHT.ordinal] * mouthLRWave

        // Subtle, ultra-natural alive micro head motion (keeps photo feeling like real video, never stiff or 3D-spinny)
        val subtleBreath = if (params.isPlaying) sin(totalTimeSec * 1.15f) else 0f
        var yawDeg = params.userDragYawDeg
        var pitchDeg = params.userDragPitchDeg
        var rollDeg = 0f

        if (params.isPlaying) {
            yawDeg += 1.6f * sin(totalTimeSec * 0.65f) + wDistrust * 2.5f
            pitchDeg += 1.1f * subtleBreath - wYawn * 3.2f + wFear * 1.8f
            rollDeg += 0.9f * sin(totalTimeSec * 0.45f) + wDistrust * 2.2f
        }

        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val rollRad = Math.toRadians(rollDeg.toDouble()).toFloat()
        val cy = cos(yawRad); val sy = sin(yawRad)
        val cp = cos(pitchRad); val sp = sin(pitchRad)
        val cr = cos(rollRad); val sr = sin(rollRad)

        // Precompute scalar expression displacements
        val lUpperDrop = leftEyeHalfH * (1.30f * blinkFactor + 0.42f * wYawn + 0.25f * wDistrust) -
            leftEyeHalfH * (0.28f * wFear)
        val lLowerLift = leftEyeHalfH * (0.30f * blinkFactor + 0.25f * wYawn + 0.22f * wDistrust) -
            leftEyeHalfH * (0.14f * wFear)
        val rUpperDrop = rightEyeHalfH * (1.30f * blinkFactor + 0.42f * wYawn + 0.15f * wDistrust) -
            rightEyeHalfH * (0.28f * wFear)
        val rLowerLift = rightEyeHalfH * (0.30f * blinkFactor + 0.25f * wYawn + 0.12f * wDistrust) -
            rightEyeHalfH * (0.14f * wFear)

        val lBrowDY = (wFear * 0.022f - wDistrust * 0.016f + wYawn * 0.006f) * faceWorldH
        val rBrowDY = (wFear * 0.022f + wDistrust * 0.008f + wYawn * 0.006f) * faceWorldH

        val mouthCavityAmount = (wYawn * 0.92f + wFear * 0.42f).coerceIn(0f, 1f)
        val jawDropY = (wYawn * 0.058f + wChew * chewVert * 0.022f + wFear * 0.024f) * faceWorldH
        val jawShiftX = (wChew * chewLat * 0.012f + wMouthLR * 0.036f + wDistrust * 0.014f) * faceWorldW

        vertexBuffer.clear()
        for (i in 0 until vertexCount) {
            val hw = headWeight[i]
            var x = restX[i]
            var y = restY[i]
            var z = restZ[i]

            // Eyes (blink, squint, widen)
            y -= leftUpperLidW[i] * lUpperDrop
            y += leftLowerLidW[i] * lLowerLift
            y -= rightUpperLidW[i] * rUpperDrop
            y += rightLowerLidW[i] * rLowerLift

            // Eyebrows
            y += leftBrowW[i] * lBrowDY
            y += rightBrowW[i] * rBrowDY
            x += leftBrowW[i] * (wDistrust * 0.010f * faceWorldW)

            // Smile
            if (wSmile > 0.001f) {
                x -= leftCornerW[i] * (wSmile * 0.018f * faceWorldW)
                x += rightCornerW[i] * (wSmile * 0.018f * faceWorldW)
                y += (leftCornerW[i] + rightCornerW[i]) * (wSmile * 0.024f * faceWorldH)
                y += upperLipW[i] * (wSmile * 0.007f * faceWorldH)
                y += (leftCheekW[i] + rightCheekW[i]) * (wSmile * 0.012f * faceWorldH)
            }

            // Puff cheeks
            if (wPuff > 0.001f) {
                x -= leftCheekW[i] * (wPuff * 0.030f * faceWorldW)
                x += rightCheekW[i] * (wPuff * 0.030f * faceWorldW)
                z += (leftCheekW[i] + rightCheekW[i]) * (wPuff * 0.018f)
                // Press lips softly inward
                x += (mouthCenterWorldX - x) * mouthAllW[i] * (wPuff * 0.14f)
            }

            // Kiss (pucker inward toward mouth center & protrude forward)
            if (wKiss > 0.001f) {
                val pucker = mouthAllW[i] * wKiss
                x += (mouthCenterWorldX - x) * pucker * 0.34f
                y += (mouthCenterWorldY - y) * pucker * 0.14f
                y += upperLipW[i] * (wKiss * 0.008f * faceWorldH)
                y -= lowerLipW[i] * (wKiss * 0.008f * faceWorldH)
                z += pucker * 0.016f
            }

            // Yawn / Chew / Fear / Mouth Left-Right jaw & mouth motion
            val jawFactor = jawW[i]
            val mouthFactor = mouthAllW[i]
            y -= jawFactor * jawDropY
            x += max(jawFactor * 0.65f, mouthFactor) * jawShiftX

            // Upper lip lifts slightly during Yawn & Fear
            y += upperLipW[i] * ((wYawn * 0.012f + wFear * 0.010f) * faceWorldH)
            // Yawn narrows mouth corners gently inward
            if (wYawn > 0.001f) {
                x += (mouthCenterWorldX - x) * (leftCornerW[i] + rightCornerW[i]) * (wYawn * 0.18f)
            }

            // Subtle natural head motion
            if (hw > 0.001f) {
                val px = x - pivotX
                val py = y - pivotY
                val pz = z - pivotZ

                val rx1 = px * cr - py * sr
                val ry1 = px * sr + py * cr
                val rx2 = rx1
                val ry2 = ry1 * cp - pz * sp
                val rz2 = ry1 * sp + pz * cp
                val rx3 = rx2 * cy + rz2 * sy
                val rz3 = -rx2 * sy + rz2 * cy

                x += (rx3 + pivotX - x) * hw
                y += (ry2 + pivotY - y) * hw
                z += (rz3 + pivotZ - z) * hw
            }

            val lidShade = max(leftUpperLidW[i], rightUpperLidW[i]) * blinkFactor
            val mouthShade = innerMouthW[i] * mouthCavityAmount

            vertexBuffer.put(x)
            vertexBuffer.put(y)
            vertexBuffer.put(z)
            vertexBuffer.put(restU[i])
            vertexBuffer.put(restV[i])
            vertexBuffer.put(lidShade)
            vertexBuffer.put(mouthShade)
        }
        vertexBuffer.flip()
    }

    private fun asymmetricBlinkCurve(t: Float): Float {
        return when {
            t < 0.30f -> {
                val p = t / 0.30f
                p * p * (3f - 2f * p)
            }
            t < 0.42f -> 1f
            else -> {
                val p = 1f - ((t - 0.42f) / 0.58f)
                p.pow(1.6f).coerceIn(0f, 1f)
            }
        }
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun averagePoint(pts: List<FacePoint3D>): FacePoint3D? {
        if (pts.isEmpty()) return null
        var sx = 0f; var sy = 0f; var sz = 0f
        for (p in pts) { sx += p.x; sy += p.y; sz += p.z }
        val n = pts.size.toFloat()
        return FacePoint3D(sx / n, sy / n, sz / n)
    }
}

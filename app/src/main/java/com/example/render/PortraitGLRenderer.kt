package com.example.render

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.face.DetectedFaceData
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class PortraitGLRenderer(
    private val onFpsMeasured: (Int) -> Unit = {}
) : GLSurfaceView.Renderer {

    @Volatile
    private var pendingFaceData: DetectedFaceData? = null

    @Volatile
    var animationParams: AnimationParams = AnimationParams()

    private var deformer: PortraitMeshDeformer? = null
    private var uploadedBitmap: Bitmap? = null

    private var meshProgram = 0
    private var textureId = 0

    private var aPosLoc = -1
    private var aTexLoc = -1
    private var aLidShadeLoc = -1
    private var aMouthShadeLoc = -1
    private var uMvpLoc = -1
    private var uTexLoc = -1

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var viewAspect = 1f
    private var lastFrameNs = System.nanoTime()
    private var totalTimeSec = 0f
    private var fpsFrames = 0
    private var fpsWindowStartNs = System.nanoTime()

    fun setFaceData(faceData: DetectedFaceData?) {
        pendingFaceData = faceData
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.08f, 0.11f, 0.17f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        meshProgram = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        aPosLoc = GLES20.glGetAttribLocation(meshProgram, "aPosition")
        aTexLoc = GLES20.glGetAttribLocation(meshProgram, "aTexCoord")
        aLidShadeLoc = GLES20.glGetAttribLocation(meshProgram, "aLidShade")
        aMouthShadeLoc = GLES20.glGetAttribLocation(meshProgram, "aMouthShade")
        uMvpLoc = GLES20.glGetUniformLocation(meshProgram, "uMvpMatrix")
        uTexLoc = GLES20.glGetUniformLocation(meshProgram, "uTexture")

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        textureId = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        uploadedBitmap = null
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewAspect = width.toFloat() / height.toFloat().coerceAtLeast(1f)
        updateProjectionMatrix()
    }

    private fun updateProjectionMatrix() {
        val imgAspect = deformer?.imageAspect ?: 0.75f
        // Frame the portrait tightly and naturally so it looks like a real video/portrait without edge gaps
        val fovY = if (viewAspect < imgAspect) {
            val baseTan = kotlin.math.tan(Math.toRadians(13.2))
            val adjustedTan = baseTan * (imgAspect / viewAspect)
            Math.toDegrees(kotlin.math.atan(adjustedTan) * 2.0).toFloat().coerceIn(18f, 65f)
        } else {
            26.2f
        }
        Matrix.perspectiveM(projMatrix, 0, fovY, viewAspect, 0.5f, 10f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 0f, 2.02f,
            0f, 0f, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val nowNs = System.nanoTime()
        val deltaSec = ((nowNs - lastFrameNs) / 1_000_000_000.0f).coerceIn(0f, 0.05f)
        lastFrameNs = nowNs

        val params = animationParams
        if (params.isPlaying) {
            totalTimeSec += deltaSec
        }

        fpsFrames++
        if (nowNs - fpsWindowStartNs >= 1_000_000_000L) {
            onFpsMeasured(fpsFrames)
            fpsFrames = 0
            fpsWindowStartNs = nowNs
        }

        val currentFace = pendingFaceData ?: return
        if (deformer?.faceData !== currentFace) {
            deformer = PortraitMeshDeformer(currentFace)
            updateProjectionMatrix()
        }
        val activeDeformer = deformer ?: return

        if (uploadedBitmap !== currentFace.bitmap && !currentFace.bitmap.isRecycled) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, currentFace.bitmap, 0)
            uploadedBitmap = currentFace.bitmap
        }

        activeDeformer.update(deltaSec, totalTimeSec, params)

        GLES20.glUseProgram(meshProgram)
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(uTexLoc, 0)

        val strideBytes = PortraitMeshDeformer.FLOATS_PER_VERTEX * 4
        val vb = activeDeformer.vertexBuffer

        vb.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, strideBytes, vb)

        vb.position(3)
        GLES20.glEnableVertexAttribArray(aTexLoc)
        GLES20.glVertexAttribPointer(aTexLoc, 2, GLES20.GL_FLOAT, false, strideBytes, vb)

        vb.position(5)
        GLES20.glEnableVertexAttribArray(aLidShadeLoc)
        GLES20.glVertexAttribPointer(aLidShadeLoc, 1, GLES20.GL_FLOAT, false, strideBytes, vb)

        vb.position(6)
        GLES20.glEnableVertexAttribArray(aMouthShadeLoc)
        GLES20.glVertexAttribPointer(aMouthShadeLoc, 1, GLES20.GL_FLOAT, false, strideBytes, vb)

        GLES20.glDrawElements(
            GLES20.GL_TRIANGLES,
            activeDeformer.indexCount,
            GLES20.GL_UNSIGNED_SHORT,
            activeDeformer.indexBuffer
        )

        GLES20.glDisableVertexAttribArray(aPosLoc)
        GLES20.glDisableVertexAttribArray(aTexLoc)
        GLES20.glDisableVertexAttribArray(aLidShadeLoc)
        GLES20.glDisableVertexAttribArray(aMouthShadeLoc)
    }

    private fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            attribute float aLidShade;
            attribute float aMouthShade;
            varying vec2 vTexCoord;
            varying float vLidShade;
            varying float vMouthShade;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vTexCoord = aTexCoord;
                vLidShade = aLidShade;
                vMouthShade = aMouthShade;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec2 vTexCoord;
            varying float vLidShade;
            varying float vMouthShade;
            void main() {
                vec4 tex = texture2D(uTexture, vTexCoord);
                // Preserve 100% photographic color fidelity (no synthetic 3D shading),
                // applying only subtle natural eyelid fold shadow & inner-mouth shading when open
                float blinkDim = 1.0 - clamp(vLidShade * 0.24, 0.0, 0.24);
                vec3 rgb = tex.rgb * blinkDim;
                float mouthBlend = clamp(vMouthShade * 0.85, 0.0, 0.85);
                vec3 mouthInterior = vec3(0.11, 0.04, 0.045);
                rgb = mix(rgb, mouthInterior, mouthBlend);
                gl_FragColor = vec4(rgb, tex.a);
            }
        """
    }
}

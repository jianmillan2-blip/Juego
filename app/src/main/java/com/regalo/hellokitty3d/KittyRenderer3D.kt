package com.regalo.hellokitty3d

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class KittyRenderer3D : GLSurfaceView.Renderer {

    enum class RoomTheme(val displayName: String, val bgColor: FloatArray) {
        PINK_BEDROOM("Cuarto Rosa", floatArrayOf(0.98f, 0.84f, 0.90f, 1.0f)),
        SKY_GARDEN("Jardín Celeste", floatArrayOf(0.78f, 0.91f, 0.99f, 1.0f)),
        STARLIGHT_LOUNGE("Salón Estrellado", floatArrayOf(0.24f, 0.19f, 0.36f, 1.0f))
    }

    enum class OutfitTheme(val displayName: String, val ribbonColor: FloatArray, val dressColor: FloatArray) {
        CLASSIC_RED("Clásico Rojo", floatArrayOf(0.92f, 0.14f, 0.24f, 1.0f), floatArrayOf(0.96f, 0.96f, 0.98f, 1.0f)),
        STRAWBERRY_PINK("Fresa Pastel", floatArrayOf(0.98f, 0.42f, 0.66f, 1.0f), floatArrayOf(1.0f, 0.78f, 0.87f, 1.0f)),
        LAVENDER_DREAM("Lavanda", floatArrayOf(0.66f, 0.48f, 0.92f, 1.0f), floatArrayOf(0.89f, 0.84f, 0.99f, 1.0f))
    }

    @Volatile
    var currentRoom: RoomTheme = RoomTheme.PINK_BEDROOM
        private set

    @Volatile
    var currentOutfit: OutfitTheme = OutfitTheme.CLASSIC_RED
        private set

    @Volatile
    var yawAngle: Float = 20f

    @Volatile
    var pitchAngle: Float = 12f

    private var foamBurstTimer: Float = 0f
    private var elapsedTime: Float = 0f
    private var lastFrameTimeNanos: Long = System.nanoTime()

    private val projectionMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)

    private var programId: Int = 0
    private var positionHandle: Int = 0
    private var colorHandle: Int = 0
    private var mvpMatrixHandle: Int = 0

    private lateinit var sphereBuffer: FloatBuffer
    private var sphereVertexCount: Int = 0

    private lateinit var cubeBuffer: FloatBuffer
    private var cubeVertexCount: Int = 0

    fun cycleRoom() {
        val values = RoomTheme.entries
        currentRoom = values[(currentRoom.ordinal + 1) % values.size]
    }

    fun cycleOutfit() {
        val values = OutfitTheme.entries
        currentOutfit = values[(currentOutfit.ordinal + 1) % values.size]
    }

    fun triggerFoamBurst() {
        foamBurstTimer = 2.0f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        val vertexShaderCode = """
            #version 300 es
            uniform mat4 uMVPMatrix;
            in vec4 vPosition;
            void main() {
                gl_Position = uMVPMatrix * vPosition;
            }
        """.trimIndent()

        val fragmentShaderCode = """
            #version 300 es
            precision mediump float;
            uniform vec4 vColor;
            out vec4 fragColor;
            void main() {
                fragColor = vColor;
            }
        """.trimIndent()

        val vertexShader = loadShader(GLES30.GL_VERTEX_SHADER, vertexShaderCode)
        val fragmentShader = loadShader(GLES30.GL_FRAGMENT_SHADER, fragmentShaderCode)

        programId = GLES30.glCreateProgram().also { prog ->
            GLES30.glAttachShader(prog, vertexShader)
            GLES30.glAttachShader(prog, fragmentShader)
            GLES30.glLinkProgram(prog)
        }

        positionHandle = GLES30.glGetAttribLocation(programId, "vPosition")
        colorHandle = GLES30.glGetUniformLocation(programId, "vColor")
        mvpMatrixHandle = GLES30.glGetUniformLocation(programId, "uMVPMatrix")

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        buildSphereGeometry(stacks = 18, slices = 24)
        buildCubeGeometry()

        lastFrameTimeNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeHeight = if (height == 0) 1 else height
        GLES30.glViewport(0, 0, width, safeHeight)
        val ratio = width.toFloat() / safeHeight.toFloat()
        Matrix.frustumM(projectionMatrix, 0, -ratio * 0.6f, ratio * 0.6f, -0.6f, 0.6f, 1.2f, 25.0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val delta = ((now - lastFrameTimeNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameTimeNanos = now
        elapsedTime += delta

        if (foamBurstTimer > 0f) {
            foamBurstTimer = (foamBurstTimer - delta).coerceAtLeast(0f)
        }

        val bg = currentRoom.bgColor
        GLES30.glClearColor(bg[0], bg[1], bg[2], bg[3])
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        GLES30.glUseProgram(programId)

        Matrix.setLookAtM(
            viewMatrix, 0,
            0.0f, 1.35f, 6.2f,
            0.0f, 0.45f, 0.0f,
            0.0f, 1.0f, 0.0f
        )

        val bobOffset = sin(elapsedTime * 2.4f) * 0.06f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.0f, bobOffset, 0.0f)
        Matrix.rotateM(modelMatrix, 0, pitchAngle, 1.0f, 0.0f, 0.0f)
        Matrix.rotateM(modelMatrix, 0, yawAngle, 0.0f, 1.0f, 0.0f)

        val characterRoot = modelMatrix.clone()

        val whiteFur = floatArrayOf(0.99f, 0.99f, 1.0f, 1.0f)
        val yellowNose = floatArrayOf(0.99f, 0.83f, 0.25f, 1.0f)
        val darkEye = floatArrayOf(0.14f, 0.12f, 0.16f, 1.0f)

        // Cuerpo / vestido
        drawPart(characterRoot, 0.0f, -0.55f, 0.0f, 0.65f, 0.68f, 0.52f, currentOutfit.dressColor)

        // Cabeza ancha característica
        drawPart(characterRoot, 0.0f, 0.42f, 0.0f, 1.05f, 0.78f, 0.72f, whiteFur)

        // Orejas
        drawPart(characterRoot, -0.58f, 1.05f, -0.04f, 0.28f, 0.36f, 0.22f, whiteFur)
        drawPart(characterRoot, 0.58f, 1.05f, -0.04f, 0.28f, 0.36f, 0.22f, whiteFur)

        // Lazo en la oreja izquierda
        drawPart(characterRoot, -0.45f, 0.95f, 0.46f, 0.22f, 0.20f, 0.18f, currentOutfit.ribbonColor)
        drawPart(characterRoot, -0.68f, 1.02f, 0.48f, 0.24f, 0.18f, 0.16f, currentOutfit.ribbonColor)
        drawPart(characterRoot, -0.22f, 0.88f, 0.48f, 0.24f, 0.18f, 0.16f, currentOutfit.ribbonColor)

        // Ojos y nariz
        drawPart(characterRoot, -0.34f, 0.34f, 0.66f, 0.09f, 0.14f, 0.08f, darkEye)
        drawPart(characterRoot, 0.34f, 0.34f, 0.66f, 0.09f, 0.14f, 0.08f, darkEye)
        drawPart(characterRoot, 0.0f, 0.24f, 0.70f, 0.14f, 0.09f, 0.08f, yellowNose)

        // Brazos y pies
        drawPart(characterRoot, -0.68f, -0.42f, 0.05f, 0.22f, 0.42f, 0.22f, whiteFur)
        drawPart(characterRoot, 0.68f, -0.42f, 0.05f, 0.22f, 0.42f, 0.22f, whiteFur)
        drawPart(characterRoot, -0.30f, -1.18f, 0.10f, 0.26f, 0.18f, 0.34f, whiteFur)
        drawPart(characterRoot, 0.30f, -1.18f, 0.10f, 0.26f, 0.18f, 0.34f, whiteFur)

        // Efecto de espuma / burbujas al tocar "Espuma"
        if (foamBurstTimer > 0f) {
            val progress = 1.0f - (foamBurstTimer / 2.0f)
            val bubbleAlpha = (foamBurstTimer / 2.0f).coerceIn(0f, 1f)
            val bubbleColor = floatArrayOf(1.0f, 1.0f, 1.0f, bubbleAlpha * 0.88f)
            for (i in 0 until 12) {
                val angle = (i * 0.5235988f) + elapsedTime * 1.8f
                val radius = 0.4f + progress * 1.45f
                val bx = cos(angle).toFloat() * radius
                val by = -0.3f + progress * 1.8f + sin(angle * 2f).toFloat() * 0.2f
                val bz = sin(angle).toFloat() * radius * 0.7f
                val bScale = (0.16f - progress * 0.08f).coerceAtLeast(0.05f)
                drawPart(characterRoot, bx, by, bz, bScale, bScale, bScale, bubbleColor)
            }
        }
    }

    private fun drawPart(
        parentMatrix: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        rgba: FloatArray
    ) {
        val partMatrix = parentMatrix.clone()
        Matrix.translateM(partMatrix, 0, tx, ty, tz)
        Matrix.scaleM(partMatrix, 0, sx, sy, sz)

        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, partMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projectionMatrix, 0, tempMatrix, 0)

        GLES30.glUniformMatrix4fv(mvpMatrixHandle, 1, false, mvpMatrix, 0)
        GLES30.glUniform4fv(colorHandle, 1, rgba, 0)

        GLES30.glVertexAttribPointer(positionHandle, 3, GLES30.GL_FLOAT, false, 0, sphereBuffer)
        GLES30.glEnableVertexAttribArray(positionHandle)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, sphereVertexCount)
        GLES30.glDisableVertexAttribArray(positionHandle)
    }

    private fun buildSphereGeometry(stacks: Int, slices: Int) {
        val vertices = ArrayList<Float>()
        for (i in 0 until stacks) {
            val phi1 = Math.PI * i / stacks
            val phi2 = Math.PI * (i + 1) / stacks

            for (j in 0 until slices) {
                val theta1 = 2.0 * Math.PI * j / slices
                val theta2 = 2.0 * Math.PI * (j + 1) / slices

                val p1 = spherePoint(phi1, theta1)
                val p2 = spherePoint(phi2, theta1)
                val p3 = spherePoint(phi2, theta2)
                val p4 = spherePoint(phi1, theta2)

                addTriangle(vertices, p1, p2, p3)
                addTriangle(vertices, p1, p3, p4)
            }
        }
        sphereVertexCount = vertices.size / 3
        sphereBuffer = toFloatBuffer(vertices.toFloatArray())
    }

    private fun spherePoint(phi: Double, theta: Double): FloatArray {
        val x = (sin(phi) * cos(theta)).toFloat()
        val y = cos(phi).toFloat()
        val z = (sin(phi) * sin(theta)).toFloat()
        return floatArrayOf(x, y, z)
    }

    private fun addTriangle(out: ArrayList<Float>, a: FloatArray, b: FloatArray, c: FloatArray) {
        out.add(a[0]); out.add(a[1]); out.add(a[2])
        out.add(b[0]); out.add(b[1]); out.add(b[2])
        out.add(c[0]); out.add(c[1]); out.add(c[2])
    }

    private fun buildCubeGeometry() {
        val coords = floatArrayOf(
            -0.5f, 0.5f, 0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f,
            -0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f
        )
        cubeVertexCount = coords.size / 3
        cubeBuffer = toFloatBuffer(coords)
    }

    private fun toFloatBuffer(data: FloatArray): FloatBuffer {
        return ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        return GLES30.glCreateShader(type).also { shader ->
            GLES30.glShaderSource(shader, shaderCode)
            GLES30.glCompileShader(shader)
        }
    }
}

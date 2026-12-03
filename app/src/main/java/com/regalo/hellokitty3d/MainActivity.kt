package com.regalo.hellokitty3d

import android.graphics.Color
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var glSurfaceView: GLSurfaceView
    private lateinit var renderer: KittyRenderer3D
    private lateinit var statusText: TextView

    private var previousX = 0f
    private var previousY = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        renderer = KittyRenderer3D()

        glSurfaceView = GLSurfaceView(this).apply {
            setEGLContextClientVersion(3)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }

        val rootLayout = FrameLayout(this)
        rootLayout.addView(
            glSurfaceView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        statusText = TextView(this).apply {
            text = formatStatus()
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.argb(150, 45, 20, 35))
            setPadding(28, 16, 28, 16)
            textSize = 14f
        }

        val topParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        ).apply {
            topMargin = 48
        }
        rootLayout.addView(statusText, topParams)

        val controlsBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(16, 16, 16, 36)
        }

        val roomButton = Button(this).apply {
            text = "Habitación"
            setOnClickListener {
                renderer.cycleRoom()
                updateStatus()
            }
        }

        val outfitButton = Button(this).apply {
            text = "Traje"
            setOnClickListener {
                renderer.cycleOutfit()
                updateStatus()
            }
        }

        val foamButton = Button(this).apply {
            text = "Espuma"
            setOnClickListener {
                renderer.triggerFoamBurst()
                updateStatus()
            }
        }

        controlsBar.addView(roomButton)
        controlsBar.addView(outfitButton)
        controlsBar.addView(foamButton)

        val bottomParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        )
        rootLayout.addView(controlsBar, bottomParams)

        glSurfaceView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    previousX = event.x
                    previousY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - previousX
                    val dy = event.y - previousY
                    if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                        renderer.yawAngle += dx * 0.45f
                        renderer.pitchAngle = (renderer.pitchAngle + dy * 0.35f).coerceIn(-25f, 65f)
                        previousX = event.x
                        previousY = event.y
                    }
                }
            }
            true
        }

        setContentView(rootLayout)
    }

    private fun updateStatus() {
        runOnUiThread {
            statusText.text = formatStatus()
        }
    }

    private fun formatStatus(): String {
        return "${renderer.currentRoom.displayName} | ${renderer.currentOutfit.displayName}"
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView.onResume()
    }

    override fun onPause() {
        super.onPause()
        glSurfaceView.onPause()
    }
}

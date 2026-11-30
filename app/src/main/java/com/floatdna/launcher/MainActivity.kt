
package com.floatdna.launcher

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.MotionEvent
import android.view.View
import android.os.SystemClock
import kotlin.math.sin
import kotlin.math.abs

private data class AppItem(
    val name: String,
    val icon: Drawable,
    val intent: Intent,
    var x: Float = 0f,
    var y: Float = 0f
)

class MainActivity : Activity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var tiltX = 0f
    private var tiltY = 0f
    private lateinit var launcherView: FloatingView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        launcherView = FloatingView()
        setContentView(launcherView)
    }

    override fun onResume() {
        super.onResume()
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            tiltX = -event.values[0] / 5f
            tiltY = event.values[1] / 5f
            launcherView.invalidate()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    inner class FloatingView : View(this@MainActivity) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val apps = mutableListOf<AppItem>()
        private val iconSize = 120f

        private var selected: AppItem? = null
        private var downX = 0f
        private var downY = 0f
        private var lastX = 0f
        private var lastY = 0f
        private var dragging = false

        init {
            paint.textSize = 34f
            paint.textAlign = Paint.Align.CENTER
            paint.color = android.graphics.Color.WHITE

            val query = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val resolved = packageManager.queryIntentActivities(query, 0)
                .sortedBy { it.loadLabel(packageManager).toString() }

            resolved.forEachIndexed { index, info ->
                val launchIntent = packageManager.getLaunchIntentForPackage(
                    info.activityInfo.packageName
                ) ?: return@forEachIndexed

                apps.add(
                    AppItem(
                        info.loadLabel(packageManager).toString(),
                        info.loadIcon(packageManager),
                        launchIntent
                    )
                )
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(android.graphics.Color.rgb(15, 15, 30))

            val t = SystemClock.uptimeMillis() / 1000f

            apps.forEachIndexed { index, app ->

                if (app.x == 0f && app.y == 0f) {
                    app.x = width / 2f + ((index % 3) - 1) * 220f
                    app.y = height / 2f + ((index / 3) - 1) * 240f
                }

                val floatY = sin(t + index) * 14f
                val x = app.x + tiltX * (index + 1) * 3f
                val y = app.y + tiltY * (index + 1) * 3f + floatY

                val rect = RectF(
                    x - iconSize / 2,
                    y - iconSize / 2,
                    x + iconSize / 2,
                    y + iconSize / 2
                )

                app.icon.setBounds(
                    rect.left.toInt(),
                    rect.top.toInt(),
                    rect.right.toInt(),
                    rect.bottom.toInt()
                )
                app.icon.draw(canvas)

                paint.color = android.graphics.Color.WHITE
                paint.textSize = 30f

                canvas.drawText(
                    app.name.take(14),
                    x,
                    y + iconSize / 2 + 40f,
                    paint
                )
            }

            postInvalidateDelayed(16)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    lastX = event.x
                    lastY = event.y
                    dragging = false

                    selected = apps.asReversed().find { app ->
                        val dx = event.x - app.x
                        val dy = event.y - app.y
                        dx * dx + dy * dy < iconSize * iconSize
                    }
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    selected?.let {
                        if (abs(event.x - downX) > 12 ||
                            abs(event.y - downY) > 12
                        ) dragging = true

                        if (dragging) {
                            it.x += event.x - lastX
                            it.y += event.y - lastY
                        }

                        lastX = event.x
                        lastY = event.y
                        invalidate()
                    }
                    return true
                }

                MotionEvent.ACTION_UP -> {
                    selected?.let {
                        if (!dragging) startActivity(it.intent)
                    }
                    selected = null
                    return true
                }
            }
            return true
        }
    }
}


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
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private data class FloatingApp(
    val label: String,
    val icon: Drawable,
    val launchIntent: Intent,
    var x: Float = 0f,
    var y: Float = 0f,
    var depth: Float = 1f,
    var initialized: Boolean = false,
    var renderedX: Float = 0f,
    var renderedY: Float = 0f
)

class MainActivity : Activity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var sensorX = 0f
    private var sensorY = 0f
    private lateinit var homeView: FloatDNAView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        homeView = FloatDNAView()
        setContentView(homeView)
    }

    override fun onResume() {
        super.onResume()

        sensorManager.getDefaultSensor(
            Sensor.TYPE_ACCELEROMETER
        )?.let {
            sensorManager.registerListener(
                this,
                it,
                SensorManager.SENSOR_DELAY_GAME
            )
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: android.hardware.SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            sensorX = (-event.values[0] / 5f).coerceIn(-3f, 3f)
            sensorY = (event.values[1] / 5f).coerceIn(-3f, 3f)
            homeView.setTilt(sensorX, sensorY)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    inner class FloatDNAView : View(this@MainActivity) {

        private val apps = mutableListOf<FloatingApp>()
        private val dockApps = mutableListOf<FloatingApp>()

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        private val iconSize = 76f
        private val dockIconSize = 54f

        private var tiltTargetX = 0f
        private var tiltTargetY = 0f
        private var smoothX = 0f
        private var smoothY = 0f

        private var activeApp: FloatingApp? = null
        private var downX = 0f
        private var downY = 0f
        private var lastX = 0f
        private var lastY = 0f
        private var moved = false

        init {
            paint.textAlign = Paint.Align.CENTER

            val query = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val resolved = packageManager.queryIntentActivities(query, 0)
                .filter {
                    it.activityInfo.packageName != packageName
                }
                .sortedBy {
                    it.loadLabel(packageManager).toString()
                }

            resolved.forEach { info ->
                val launchIntent =
                    packageManager.getLaunchIntentForPackage(
                        info.activityInfo.packageName
                    ) ?: return@forEach

                apps.add(
                    FloatingApp(
                        info.loadLabel(packageManager).toString(),
                        info.loadIcon(packageManager),
                        launchIntent
                    )
                )
            }

            dockApps.addAll(apps.take(5))
            apps.removeAll(dockApps.toSet())
        }

        fun setTilt(x: Float, y: Float) {
            tiltTargetX = x
            tiltTargetY = y
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            canvas.drawColor(
                android.graphics.Color.rgb(12, 14, 23)
            )

            smoothX += (tiltTargetX - smoothX) * 0.08f
            smoothY += (tiltTargetY - smoothY) * 0.08f

            val t = SystemClock.uptimeMillis() / 1000f

            drawClock(canvas)

            apps.forEachIndexed { index, app ->

                if (!app.initialized) {
                    val random = Random(index + 100)

                    app.x = random.nextFloat() *
                        (width.toFloat() - 140f) + 70f

                    app.y = random.nextFloat() *
                        (height.toFloat() * 0.55f) + 200f

                    app.depth = 0.6f +
                        random.nextFloat() * 1.1f

                    app.initialized = true
                }

                val driftX = sin(t * 0.55f + index) * 5f
                val driftY = sin(t * 0.8f + index * 1.7f) * 10f

                val size = iconSize *
                    app.depth.coerceIn(0.75f, 1.2f)

                val x = app.x + smoothX *
                    app.depth * 24f + driftX

                val y = app.y + smoothY *
                    app.depth * 24f + driftY

                app.renderedX = x
                app.renderedY = y

                drawIcon(canvas, app, x, y, size)
            }

            drawDock(canvas)
            drawSearch(canvas)

            postInvalidateOnAnimation()
        }

        private fun drawClock(canvas: Canvas) {
            paint.color = android.graphics.Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 58f

            val now = java.text.SimpleDateFormat(
                "HH:mm",
                java.util.Locale.getDefault()
            ).format(java.util.Date())

            canvas.drawText(
                now,
                width / 2f,
                100f,
                paint
            )

            paint.textSize = 23f
            paint.alpha = 190

            val date = java.text.SimpleDateFormat(
                "EEE, dd MMM",
                java.util.Locale.getDefault()
            ).format(java.util.Date())

            canvas.drawText(
                date,
                width / 2f,
                138f,
                paint
            )

            paint.alpha = 255
        }

        private fun drawIcon(
            canvas: Canvas,
            app: FloatingApp,
            x: Float,
            y: Float,
            size: Float
        ) {
            val bounds = RectF(
                x - size / 2,
                y - size / 2,
                x + size / 2,
                y + size / 2
            )

            app.icon.setBounds(
                bounds.left.toInt(),
                bounds.top.toInt(),
                bounds.right.toInt(),
                bounds.bottom.toInt()
            )

            app.icon.draw(canvas)

            paint.color = android.graphics.Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 22f
            paint.alpha = 230

            canvas.drawText(
                app.label.take(16),
                x,
                y + size / 2 + 26f,
                paint
            )

            paint.alpha = 255
        }

        private fun drawDock(canvas: Canvas) {
            val count = dockApps.size
            if (count == 0) return

            val spacing = width.toFloat() / (count + 1)
            val y = height - 155f

            dockApps.forEachIndexed { index, app ->
                val x = spacing * (index + 1)

                app.x = x
                app.y = y
                app.renderedX = x
                app.renderedY = y
                app.initialized = true

                drawIcon(canvas, app, x, y, dockIconSize)
            }
        }

        private fun drawSearch(canvas: Canvas) {
            val rect = RectF(
                28f,
                height - 95f,
                width - 28f,
                height - 35f
            )

            paint.color = android.graphics.Color.argb(
                65, 255, 255, 255
            )

            canvas.drawRoundRect(
                rect, 32f, 32f, paint
            )

            paint.color = android.graphics.Color.WHITE
            paint.textAlign = Paint.Align.LEFT
            paint.textSize = 26f
            paint.alpha = 210

            canvas.drawText(
                "⌕   Search apps",
                55f,
                height - 57f,
                paint
            )

            paint.alpha = 255
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {

            when (event.action) {

                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    lastX = event.x
                    lastY = event.y
                    moved = false

                    activeApp = (apps + dockApps)
                        .asReversed()
                        .find { app ->
                            val size = if (dockApps.contains(app)) {
                                dockIconSize
                            } else {
                                iconSize * app.depth.coerceIn(
                                    0.75f, 1.2f
                                )
                            }

                            val dx = event.x - app.renderedX
                            val dy = event.y - app.renderedY

                            dx * dx + dy * dy <
                                (size * size)
                        }

                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    activeApp?.let { app ->

                        if (abs(event.x - downX) > 12f ||
                            abs(event.y - downY) > 12f
                        ) {
                            moved = true
                        }

                        if (moved && !dockApps.contains(app)) {
                            app.x += event.x - lastX
                            app.y += event.y - lastY
                        }

                        lastX = event.x
                        lastY = event.y

                        invalidate()
                    }

                    return true
                }

                MotionEvent.ACTION_UP -> {
                    activeApp?.let { app ->
                        if (!moved) {
                            startActivity(app.launchIntent)
                        }
                    }

                    activeApp = null
                    return true
                }
            }

            return true
        }
    }
}

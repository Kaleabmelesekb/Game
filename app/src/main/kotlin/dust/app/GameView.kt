package dust.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.MotionEvent
import android.view.View
import dust.core.Car
import dust.core.CarKind
import dust.core.Game
import dust.core.GameEvent
import dust.core.Input
import dust.core.MissionType
import dust.core.Overlay
import dust.core.Tile
import dust.core.World
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Draws the game, reads the touch controls and runs the loop. All rules live in :core. */
class GameView(context: Context) : View(context) {
    private val d = resources.displayMetrics.density
    private val prefs = context.getSharedPreferences("dustcity", Context.MODE_PRIVATE)

    private val world = World(1)
    private val game = Game(world, System.nanoTime())
    private val input = Input()

    private var started = false
    private var running = true
    private var lastNanos = 0L

    // Touch state
    private var stickId = -1
    private var stickX0 = 0f
    private var stickY0 = 0f
    private var actionId = -1
    private var enterId = -1

    // Camera
    private var camX = game.px
    private var camY = game.py
    private var zoom = 1f

    private val minimap: Bitmap = buildMinimap()
    private var tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 45)
    } catch (e: RuntimeException) {
        null
    }
    private var lastTone = 0L

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
    }
    private val rect = RectF()
    private val path = Path()
    private val bmpPaint = Paint().apply { isFilterBitmap = false }

    init {
        keepScreenOn = true
        isFocusable = true
        game.cash = prefs.getInt("cash", 0)
    }

    fun pauseGame() {
        running = false
        save()
    }

    fun resumeGame() {
        running = true
        lastNanos = 0L
        postInvalidateOnAnimation()
    }

    fun save() {
        prefs.edit().putInt("cash", game.cash).apply()
    }

    // ------------------------------------------------------------------ touch

    private fun btnA() = floatArrayOf(width - 205f * d, height - 62f * d, 34f * d)
    private fun btnB() = floatArrayOf(width - 82f * d, height - 92f * d, 48f * d)

    private fun inside(b: FloatArray, x: Float, y: Float) = hypot(x - b[0], y - b[1]) <= b[2] * 1.25f

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                val id = e.getPointerId(i)
                val x = e.getX(i)
                val y = e.getY(i)
                if (!started) {
                    started = true
                    return true
                }
                if (inside(btnB(), x, y)) {
                    actionId = id
                    input.action = true
                } else if (inside(btnA(), x, y)) {
                    enterId = id
                    input.enter = true
                } else if (x < width * 0.5f && stickId == -1) {
                    stickId = id
                    stickX0 = x
                    stickY0 = y
                    input.moveX = 0f
                    input.moveY = 0f
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) {
                    if (e.getPointerId(i) == stickId) {
                        val r = 60f * d
                        var dx = e.getX(i) - stickX0
                        var dy = e.getY(i) - stickY0
                        val len = hypot(dx, dy)
                        if (len > r) {
                            // The stick follows your thumb instead of stopping at its edge.
                            stickX0 += dx / len * (len - r)
                            stickY0 += dy / len * (len - r)
                            dx = dx / len * r
                            dy = dy / len * r
                        }
                        input.moveX = dx / r
                        input.moveY = dy / r
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val i = e.actionIndex
                val id = e.getPointerId(i)
                if (e.actionMasked == MotionEvent.ACTION_CANCEL) {
                    stickId = -1
                    actionId = -1
                    enterId = -1
                    input.moveX = 0f
                    input.moveY = 0f
                    input.action = false
                } else {
                    if (id == stickId) {
                        stickId = -1
                        input.moveX = 0f
                        input.moveY = 0f
                    }
                    if (id == actionId) {
                        actionId = -1
                        input.action = false
                    }
                    if (id == enterId) enterId = -1
                }
            }
        }
        return true
    }

    // ------------------------------------------------------------------ loop

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = if (lastNanos == 0L) 0f else (now - lastNanos) / 1e9f
        lastNanos = now
        if (started && running) {
            game.update(dt, input)
            playSounds()
        }
        updateCamera(dt)
        canvas.drawColor(Color.rgb(32, 36, 43))
        drawWorld(canvas)
        drawHud(canvas)
        if (!started) drawTitle(canvas)
        if (running) postInvalidateOnAnimation()
    }

    private fun playSounds() {
        val t = tone ?: return
        val now = System.currentTimeMillis()
        if (now - lastTone < 90L) return
        for (e in game.events) {
            val code = when (e) {
                GameEvent.CASH -> ToneGenerator.TONE_PROP_ACK
                GameEvent.CRASH -> ToneGenerator.TONE_PROP_BEEP
                GameEvent.WANTED -> ToneGenerator.TONE_CDMA_ALERT_NETWORK_LITE
                GameEvent.WASTED, GameEvent.BUSTED, GameEvent.MISSION_FAIL -> ToneGenerator.TONE_SUP_ERROR
                GameEvent.MISSION_DONE -> ToneGenerator.TONE_PROP_PROMPT
                else -> -1
            }
            if (code >= 0) {
                try {
                    t.startTone(code, 90)
                } catch (ex: RuntimeException) {
                    // Sound is a bonus; never let it stop the game.
                }
                lastTone = now
                return
            }
        }
    }

    private fun updateCamera(dt: Float) {
        val c = game.inCar
        val speed = c?.speed ?: 0f
        val ang = game.pAngle
        val tx = game.px + cos(ang) * speed * 0.25f
        val ty = game.py + sin(ang) * speed * 0.25f
        val k = min(1f, 5f * dt)
        camX += (tx - camX) * k
        camY += (ty - camY) * k
        val base = height / 520f
        val goal = base * (1f - 0.24f * min(1f, abs(speed) / 280f))
        zoom += (goal - zoom) * min(1f, 2f * dt)
        if (zoom <= 0f) zoom = base
    }

    // ------------------------------------------------------------------ world

    private fun drawWorld(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val ts = world.tileSize
        canvas.save()
        canvas.translate(w / 2f, h / 2f)
        canvas.scale(zoom, zoom)
        canvas.translate(-camX, -camY)

        val left = camX - w / 2f / zoom
        val right = camX + w / 2f / zoom
        val top = camY - h / 2f / zoom
        val bottom = camY + h / 2f / zoom
        val x0 = max(0, floor(left / ts).toInt())
        val x1 = min(world.size - 1, floor(right / ts).toInt())
        val y0 = max(0, floor(top / ts).toInt())
        val y1 = min(world.size - 1, floor(bottom / ts).toInt())

        for (ty in y0..y1) {
            for (tx in x0..x1) {
                val t = world.tile(tx, ty)
                paint.style = Paint.Style.FILL
                paint.color = when (t) {
                    Tile.ROAD -> Color.rgb(58, 61, 66)
                    Tile.SIDEWALK -> Color.rgb(186, 182, 170)
                    Tile.PARK -> Color.rgb(92, 150, 84)
                    Tile.BUILDING -> Color.rgb(40, 42, 48)
                }
                canvas.drawRect(tx * ts, ty * ts, (tx + 1) * ts, (ty + 1) * ts, paint)
                if (t == Tile.ROAD) {
                    paint.color = Color.rgb(214, 196, 96)
                    val horizontal = ty % 10 == 1 && tx % 10 >= 3
                    val vertical = tx % 10 == 1 && ty % 10 >= 3
                    if (horizontal && tx % 2 == 0) canvas.drawRect(tx * ts + 8f, ty * ts + ts / 2f - 1f, tx * ts + ts - 8f, ty * ts + ts / 2f + 1f, paint)
                    if (vertical && ty % 2 == 0) canvas.drawRect(tx * ts + ts / 2f - 1f, ty * ts + 8f, tx * ts + ts / 2f + 1f, ty * ts + ts - 8f, paint)
                }
            }
        }

        for (b in world.blocks) {
            val bl = b.tx0 * ts
            val bt = b.ty0 * ts
            val br = (b.tx1 + 1) * ts
            val bb = (b.ty1 + 1) * ts
            if (br < left || bl > right || bb < top || bt > bottom) continue
            if (b.park) {
                paint.color = Color.rgb(54, 112, 62)
                for (i in 0 until 7) {
                    val hx = ((b.tx0 * 73856093) xor (b.ty0 * 19349663) xor (i * 83492791)) and 0xffff
                    val hy = ((b.tx0 * 19349663) xor (b.ty0 * 83492791) xor (i * 73856093)) and 0xffff
                    canvas.drawCircle(bl + 16f + (hx % 1000) / 1000f * (br - bl - 32f), bt + 16f + (hy % 1000) / 1000f * (bb - bt - 32f), 12f, paint)
                }
            } else {
                paint.color = Color.argb(90, 0, 0, 0)
                canvas.drawRect(bl + 7f, bt + 9f, br + 7f, bb + 9f, paint)
                paint.color = ROOFS[b.shade]
                canvas.drawRect(bl, bt, br, bb, paint)
                paint.color = Color.argb(46, 255, 255, 255)
                canvas.drawRect(bl + 10f, bt + 10f, br - 10f, bb - 10f, paint)
                paint.color = Color.argb(70, 0, 0, 0)
                canvas.drawRect(bl + 22f, bt + 22f, bl + 54f, bt + 46f, paint)
                canvas.drawRect(br - 60f, bb - 52f, br - 28f, bb - 28f, paint)
            }
        }

        for (p in game.pickups) {
            paint.color = Color.rgb(96, 200, 110)
            canvas.drawRoundRect(p.x - 6f, p.y - 4f, p.x + 6f, p.y + 4f, 2f, 2f, paint)
        }

        drawMarker(canvas)

        for (c in game.cars) {
            if (c.x < left - 40f || c.x > right + 40f || c.y < top - 40f || c.y > bottom + 40f) continue
            drawCar(canvas, c)
        }

        for (p in game.peds) {
            if (!p.alive) continue
            paint.color = Color.argb(80, 0, 0, 0)
            canvas.drawCircle(p.x + 1.5f, p.y + 2f, 5f, paint)
            paint.color = p.color
            canvas.drawCircle(p.x, p.y, 5f, paint)
        }

        if (game.inCar == null && game.overlay == Overlay.NONE) {
            val px = game.px
            val py = game.py
            paint.color = Color.argb(80, 0, 0, 0)
            canvas.drawCircle(px + 1.5f, py + 2f, 7f, paint)
            paint.color = Color.rgb(48, 120, 220)
            canvas.drawCircle(px, py, 7f, paint)
            paint.color = Color.rgb(230, 190, 150)
            canvas.drawCircle(px + cos(game.pAngle) * 2f, py + sin(game.pAngle) * 2f, 4.5f, paint)
            paint.color = Color.rgb(30, 30, 34)
            paint.strokeWidth = 3f
            canvas.drawLine(px, py, px + cos(game.pAngle) * 15f, py + sin(game.pAngle) * 15f, paint)
        }

        for (b in game.bullets) {
            paint.color = if (b.fromPlayer) Color.rgb(255, 232, 120) else Color.rgb(255, 120, 80)
            paint.strokeWidth = 2.5f
            canvas.drawLine(b.x, b.y, b.x - b.vx * 0.022f, b.y - b.vy * 0.022f, paint)
        }
        canvas.restore()

        // Night
        val phase = (game.time / 180f) % 1f
        val night = 0.5f - 0.5f * cos(2f * PI.toFloat() * phase)
        val a = ((night - 0.55f) / 0.4f).coerceIn(0f, 1f) * 120f
        if (a > 1f) {
            paint.color = Color.argb(a.toInt(), 8, 12, 40)
            canvas.drawRect(0f, 0f, w, h, paint)
        }
    }

    private fun drawCar(canvas: Canvas, c: Car) {
        canvas.save()
        canvas.translate(c.x, c.y)
        canvas.rotate(c.angle * 180f / PI.toFloat())
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(80, 0, 0, 0)
        rect.set(-15f, -7f, 17f, 11f)
        canvas.drawRoundRect(rect, 4f, 4f, paint)
        if (c.wreck) {
            paint.color = Color.rgb(48, 48, 52)
            rect.set(-16f, -8f, 16f, 8f)
            canvas.drawRoundRect(rect, 3f, 3f, paint)
            paint.color = Color.argb(110, 30, 30, 30)
            canvas.drawCircle(-2f, -1f, 9f, paint)
            canvas.restore()
            return
        }
        paint.color = c.color
        rect.set(-16f, -8f, 16f, 8f)
        canvas.drawRoundRect(rect, 3f, 3f, paint)
        paint.color = Color.argb(200, 30, 38, 48)
        canvas.drawRect(3f, -6f, 10f, 6f, paint)
        canvas.drawRect(-11f, -6f, -6f, 6f, paint)
        if (c.kind == CarKind.POLICE) {
            paint.color = Color.rgb(28, 30, 36)
            canvas.drawRect(-5f, -8f, 1f, 8f, paint)
            val on = ((game.time * 6f).toInt() % 2) == 0
            paint.color = if (on) Color.rgb(240, 50, 50) else Color.rgb(60, 110, 255)
            canvas.drawRect(-3f, -5f, -1f, 5f, paint)
        }
        paint.color = Color.rgb(255, 238, 170)
        canvas.drawRect(15f, -7f, 16.5f, -4f, paint)
        canvas.drawRect(15f, 4f, 16.5f, 7f, paint)
        canvas.restore()
    }

    private fun drawMarker(canvas: Canvas) {
        val m = game.mission ?: return
        val mk = game.marker() ?: return
        val color = when {
            m.stage == 0 -> Color.rgb(70, 150, 255)
            m.stage == 1 -> Color.rgb(255, 205, 70)
            else -> Color.rgb(90, 220, 120)
        }
        val r = 26f + 4f * sin(game.time * 4f)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(70, Color.red(color), Color.green(color), Color.blue(color))
        canvas.drawCircle(mk[0], mk[1], r, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = color
        canvas.drawCircle(mk[0], mk[1], r, paint)
        paint.style = Paint.Style.FILL
        text.color = color
        text.textSize = 22f
        canvas.drawText(if (m.stage == 0) "!" else if (m.stage == 1 && m.type == MissionType.COURIER) "P" else if (m.type == MissionType.STEAL && m.stage == 1) "CAR" else "GO", mk[0], mk[1] + 8f, text)
        text.color = Color.WHITE
    }

    // ------------------------------------------------------------------ HUD

    private fun label(canvas: Canvas, s: String, x: Float, y: Float, size: Float, align: Paint.Align = Paint.Align.LEFT) {
        text.textSize = size
        text.textAlign = align
        text.color = Color.argb(150, 0, 0, 0)
        canvas.drawText(s, x + 1.5f * d, y + 1.5f * d, text)
        text.color = Color.WHITE
        canvas.drawText(s, x, y, text)
        text.textAlign = Paint.Align.CENTER
    }

    private fun drawHud(canvas: Canvas) {
        if (!started) return
        val w = width.toFloat()
        val h = height.toFloat()
        val m = 26f * d
        paint.style = Paint.Style.FILL

        // Health
        paint.color = Color.argb(120, 0, 0, 0)
        rect.set(m, m, m + 150f * d, m + 12f * d)
        canvas.drawRoundRect(rect, 6f * d, 6f * d, paint)
        val hpNow = if (game.inCar != null) game.inCar!!.hp else game.hp
        paint.color = if (game.inCar != null) Color.rgb(240, 160, 60) else Color.rgb(226, 70, 62)
        rect.set(m, m, m + 150f * d * (hpNow / 100f).coerceIn(0f, 1f), m + 12f * d)
        canvas.drawRoundRect(rect, 6f * d, 6f * d, paint)
        label(canvas, "$" + game.cash, m, m + 42f * d, 24f * d)

        // Job
        val job = game.mission
        if (job != null) {
            val s = when {
                job.stage == 0 -> "New job: go to the blue marker"
                job.type == MissionType.COURIER && job.stage == 1 -> "Pick up the package"
                job.type == MissionType.COURIER -> "Deliver the package"
                job.stage == 1 -> "Steal the gold car"
                else -> "Drive it to the garage"
            }
            val t = if (job.stage == 0) "" else "  " + clock(job.timer)
            label(canvas, s + t + "   $" + job.reward, m, m + 70f * d, 14f * d)
        }

        // Stars
        val cx = w / 2f
        for (i in 0 until 5) {
            starPath(cx + (i - 2) * 26f * d, m + 12f * d, 11f * d)
            if (i < game.stars) {
                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(255, 214, 70)
            } else {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.6f * d
                paint.color = Color.argb(130, 255, 255, 255)
            }
            canvas.drawPath(path, paint)
        }
        paint.style = Paint.Style.FILL
        if (game.bustProgress > 0.01f) {
            paint.color = Color.argb(140, 0, 0, 0)
            rect.set(cx - 60f * d, m + 32f * d, cx + 60f * d, m + 38f * d)
            canvas.drawRoundRect(rect, 3f * d, 3f * d, paint)
            paint.color = Color.rgb(80, 140, 255)
            rect.set(cx - 60f * d, m + 32f * d, cx - 60f * d + 120f * d * game.bustProgress, m + 38f * d)
            canvas.drawRoundRect(rect, 3f * d, 3f * d, paint)
        }
        if (game.toastTimer > 0f) label(canvas, game.toast, cx, m + 66f * d, 17f * d, Paint.Align.CENTER)

        drawMinimap(canvas, w - m - 62f * d, m + 66f * d, 62f * d)
        drawControls(canvas, h)

        if (game.overlay != Overlay.NONE) {
            paint.color = if (game.overlay == Overlay.WASTED) Color.argb(120, 150, 20, 20) else Color.argb(120, 20, 50, 150)
            canvas.drawRect(0f, 0f, w, h, paint)
            label(canvas, if (game.overlay == Overlay.WASTED) "WASTED" else "BUSTED", cx, h / 2f + 20f * d, 64f * d, Paint.Align.CENTER)
        }
    }

    private fun clock(seconds: Float): String {
        val s = max(0, seconds.toInt())
        return (s / 60).toString() + ":" + (s % 60).toString().padStart(2, '0')
    }

    private fun starPath(cx: Float, cy: Float, r: Float) {
        path.reset()
        for (i in 0 until 10) {
            val rr = if (i % 2 == 0) r else r * 0.45f
            val a = (-PI / 2 + i * PI / 5).toFloat()
            val x = cx + cos(a) * rr
            val y = cy + sin(a) * rr
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun drawMinimap(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val ts = world.tileSize
        val span = 24f // tiles from the middle to the edge
        val scale = r / span
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(24, 26, 30)
        canvas.drawCircle(cx, cy, r, paint)
        canvas.save()
        path.reset()
        path.addCircle(cx, cy, r, Path.Direction.CW)
        canvas.clipPath(path)
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.translate(-game.px / ts, -game.py / ts)
        canvas.drawBitmap(minimap, 0f, 0f, bmpPaint)
        canvas.restore()

        fun dot(x: Float, y: Float, color: Int, size: Float) {
            var dx = (x - game.px) / ts * scale
            var dy = (y - game.py) / ts * scale
            val len = hypot(dx, dy)
            if (len > r - 4f * d) {
                dx = dx / len * (r - 4f * d)
                dy = dy / len * (r - 4f * d)
            }
            paint.color = color
            canvas.drawCircle(cx + dx, cy + dy, size, paint)
        }
        for (c in game.cars) {
            if (c.kind == CarKind.POLICE && !c.wreck) dot(c.x, c.y, if (((game.time * 4f).toInt() % 2) == 0) Color.rgb(240, 60, 60) else Color.rgb(70, 120, 255), 3f * d)
        }
        game.marker()?.let { dot(it[0], it[1], Color.rgb(255, 214, 70), 4f * d) }

        // You, as an arrow
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(game.pAngle * 180f / PI.toFloat() + 90f)
        path.reset()
        path.moveTo(0f, -6f * d)
        path.lineTo(4.5f * d, 5f * d)
        path.lineTo(0f, 2.5f * d)
        path.lineTo(-4.5f * d, 5f * d)
        path.close()
        paint.color = Color.WHITE
        canvas.drawPath(path, paint)
        canvas.restore()

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * d
        paint.color = Color.argb(200, 255, 255, 255)
        canvas.drawCircle(cx, cy, r, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawControls(canvas: Canvas, h: Float) {
        // Stick
        val bx = if (stickId != -1) stickX0 else 120f * d
        val by = if (stickId != -1) stickY0 else h - 110f * d
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(if (stickId != -1) 70 else 40, 255, 255, 255)
        canvas.drawCircle(bx, by, 60f * d, paint)
        paint.color = Color.argb(if (stickId != -1) 150 else 80, 255, 255, 255)
        canvas.drawCircle(bx + input.moveX * 60f * d, by + input.moveY * 60f * d, 26f * d, paint)

        val inCar = game.inCar != null
        button(canvas, btnA(), if (inCar) "OUT" else "IN", enterId != -1)
        button(canvas, btnB(), if (inCar) "BRAKE" else "FIRE", actionId != -1)
    }

    private fun button(canvas: Canvas, b: FloatArray, label: String, down: Boolean) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(if (down) 140 else 70, 255, 255, 255)
        canvas.drawCircle(b[0], b[1], b[2], paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * d
        paint.color = Color.argb(150, 255, 255, 255)
        canvas.drawCircle(b[0], b[1], b[2], paint)
        paint.style = Paint.Style.FILL
        text.textSize = 13f * d
        text.color = Color.WHITE
        canvas.drawText(label, b[0], b[1] + 5f * d, text)
    }

    private fun drawTitle(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(170, 12, 14, 18)
        canvas.drawRect(0f, 0f, w, h, paint)
        label(canvas, "DUST CITY", w / 2f, h / 2f - 20f * d, 54f * d, Paint.Align.CENTER)
        label(canvas, "Left thumb: move or steer. IN gets you in a car. FIRE shoots.", w / 2f, h / 2f + 22f * d, 15f * d, Paint.Align.CENTER)
        label(canvas, "Take jobs from the blue marker. Hurt people and the police come.", w / 2f, h / 2f + 46f * d, 15f * d, Paint.Align.CENTER)
        label(canvas, "Tap to play", w / 2f, h / 2f + 92f * d, 22f * d, Paint.Align.CENTER)
    }

    private fun buildMinimap(): Bitmap {
        val bmp = Bitmap.createBitmap(world.size, world.size, Bitmap.Config.ARGB_8888)
        for (y in 0 until world.size) {
            for (x in 0 until world.size) {
                bmp.setPixel(
                    x, y,
                    when (world.tile(x, y)) {
                        Tile.ROAD -> Color.rgb(120, 124, 132)
                        Tile.SIDEWALK -> Color.rgb(80, 82, 88)
                        Tile.PARK -> Color.rgb(60, 118, 66)
                        Tile.BUILDING -> Color.rgb(34, 36, 42)
                    },
                )
            }
        }
        return bmp
    }

    companion object {
        private val ROOFS = intArrayOf(
            Color.rgb(150, 112, 96), Color.rgb(104, 122, 150), Color.rgb(140, 140, 128),
            Color.rgb(120, 100, 140), Color.rgb(160, 134, 90), Color.rgb(96, 130, 118),
        )
    }
}

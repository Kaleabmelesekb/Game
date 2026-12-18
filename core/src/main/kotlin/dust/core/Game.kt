package dust.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val PI_F = Math.PI.toFloat()
private const val HALF_PI = PI_F / 2f

fun angleDiff(to: Float, from: Float): Float {
    var d = (to - from) % (2f * PI_F)
    if (d > PI_F) d -= 2f * PI_F
    if (d < -PI_F) d += 2f * PI_F
    return d
}

/**
 * The whole game: the player, traffic, police, pedestrians, jobs. No Android in here.
 * Call [update] once per frame.
 */
class Game(val world: World = World(), seed: Long = 7L) {
    private val rnd = java.util.Random(seed)

    var px = 0f
    var py = 0f
    var pAngle = 0f
    var hp = 100f
    var cash = 0
    var inCar: Car? = null

    val cars = ArrayList<Car>()
    val peds = ArrayList<Ped>()
    val bullets = ArrayList<Bullet>()
    val pickups = ArrayList<Pickup>()
    val events = ArrayList<GameEvent>()

    var heat = 0f
    val stars: Int
        get() {
            var n = 0
            for (t in STAR_AT) if (heat >= t) n++
            return n
        }

    var time = 0f
    var overlay = Overlay.NONE
    var overlayTimer = 0f
    var mission: Mission? = null
    var toast = ""
    var toastTimer = 0f

    var kills = 0
    var missionsDone = 0

    private var bustedFor = 0f
    val bustProgress get() = (bustedFor / BUST_TIME).coerceIn(0f, 1f)

    private val flow = IntArray(world.size * world.size)
    private var flowTimer = 0f
    private var shootCd = 0f
    private var spawnCarTimer = 0f
    private var spawnPedTimer = 0f
    private var spawnPoliceTimer = 0f
    private var spawnPickupTimer = 0f
    private var missionCooldown = 2f
    private var ctrlThrottle = 0f
    private var ctrlSteer = 0f
    private var ctrlBrake = false

    init {
        val s = world.tileSize
        px = world.centerX(START_TILE)
        py = world.centerY(START_TILE)
        // A few parked cars near the start so you can steal one straight away.
        parked(45.5f * s, 40.7f * s, 0f, COLORS[0])
        parked(48.5f * s, 42.3f * s, PI_F, COLORS[3])
        parked(40.7f * s, 46.5f * s, HALF_PI, COLORS[5])
        repeat(18) { spawnCivilian(250f, 1000f) }
        repeat(18) { spawnPed(150f, 700f) }
        repeat(10) { spawnPickup(100f, 800f) }
    }

    private fun parked(x: Float, y: Float, a: Float, color: Int) {
        cars.add(Car(x, y, a, CarKind.CIVILIAN, color))
    }

    fun say(text: String, seconds: Float = 3f) {
        toast = text
        toastTimer = seconds
    }

    private fun dist(ax: Float, ay: Float, bx: Float, by: Float) = hypot(ax - bx, ay - by)

    // ------------------------------------------------------------------ update

    fun update(rawDt: Float, input: Input) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        events.clear()
        if (toastTimer > 0f) toastTimer -= dt
        if (overlay != Overlay.NONE) {
            overlayTimer -= dt
            if (overlayTimer <= 0f) respawn()
            input.enter = false
            return
        }
        time += dt
        updatePlayer(dt, input)
        updateCars(dt)
        resolveCarCollisions()
        updatePeds(dt)
        updateBullets(dt)
        updatePickups()
        updateWanted(dt)
        updateMission(dt)
        spawning(dt)
        input.enter = false
    }

    // ------------------------------------------------------------------ player

    private fun updatePlayer(dt: Float, input: Input) {
        shootCd -= dt
        val car = inCar
        if (input.enter) {
            if (car != null) exitCar(car) else tryEnterCar()
        }
        val c = inCar
        if (c != null) {
            ctrlThrottle = -input.moveY
            ctrlSteer = input.moveX
            ctrlBrake = input.action
            px = c.x
            py = c.y
            pAngle = c.angle
            return
        }
        val len = hypot(input.moveX, input.moveY)
        if (len > 0.1f) {
            val m = min(len, 1f)
            val target = atan2(input.moveY, input.moveX)
            pAngle += angleDiff(target, pAngle) * min(1f, 14f * dt)
            val step = PLAYER_SPEED * m * dt
            moveOnFoot(cos(target) * step, sin(target) * step)
        }
        if (input.action && shootCd <= 0f) shoot()
    }

    private fun walkBlocked(x: Float, y: Float): Boolean {
        val r = 7f
        return world.solidAt(x - r, y - r) || world.solidAt(x + r, y - r) ||
            world.solidAt(x - r, y + r) || world.solidAt(x + r, y + r)
    }

    private fun moveOnFoot(dx: Float, dy: Float) {
        if (!walkBlocked(px + dx, py)) px += dx
        if (!walkBlocked(px, py + dy)) py += dy
    }

    private fun shoot() {
        shootCd = 0.28f
        val bx = px + cos(pAngle) * 14f
        val by = py + sin(pAngle) * 14f
        bullets.add(Bullet(bx, by, cos(pAngle) * BULLET_SPEED, sin(pAngle) * BULLET_SPEED, true))
        events.add(GameEvent.SHOT)
        for (p in peds) {
            if (p.alive && dist(p.x, p.y, px, py) < 300f) scare(p, px, py, 4f)
        }
        addHeat(0.6f)
    }

    private fun scare(p: Ped, fx: Float, fy: Float, seconds: Float) {
        p.flee = seconds
        p.fleeX = fx
        p.fleeY = fy
    }

    private fun tryEnterCar() {
        var best: Car? = null
        var bd = ENTER_RANGE
        for (c in cars) {
            if (c.wreck || c.occupied) continue
            val d = dist(c.x, c.y, px, py)
            if (d < bd) {
                bd = d
                best = c
            }
        }
        val c = best ?: return
        if (c.rail && abs(c.speed) > 5f) {
            events.add(GameEvent.CARJACK)
            addHeat(12f)
        }
        if (c.kind == CarKind.POLICE) addHeat(35f)
        c.rail = false
        c.occupied = true
        c.stuck = 0f
        inCar = c
        px = c.x
        py = c.y
        events.add(GameEvent.ENTER)
    }

    private fun exitCar(c: Car) {
        c.occupied = false
        inCar = null
        val side = c.angle + HALF_PI
        val tries = arrayOf(floatArrayOf(side, 26f), floatArrayOf(side + PI_F, 26f), floatArrayOf(c.angle + PI_F, 30f), floatArrayOf(c.angle, 30f))
        for (t in tries) {
            val nx = c.x + cos(t[0]) * t[1]
            val ny = c.y + sin(t[0]) * t[1]
            if (!walkBlocked(nx, ny)) {
                px = nx
                py = ny
                return
            }
        }
        px = c.x
        py = c.y
    }

    /** Throw the player out of a car that has stopped working. */
    private fun ejectFromWreck(c: Car) {
        if (inCar !== c) return
        exitCar(c)
        hp -= 25f
        say("Your car is wrecked")
        if (hp <= 0f) wasted()
    }

    // ------------------------------------------------------------------ cars

    private fun updateCars(dt: Float) {
        if (stars > 0) {
            flowTimer -= dt
            if (flowTimer <= 0f) {
                flowTimer = 0.35f
                world.flowField(floor(px / world.tileSize).toInt(), floor(py / world.tileSize).toInt(), flow)
            }
        }
        for (c in cars) {
            if (c.wreck) {
                c.speed = 0f
                c.wreckFor += dt
                continue
            }
            c.shootCd -= dt
            when {
                c === inCar -> {
                    drive(c, ctrlThrottle, ctrlSteer, ctrlBrake, dt)
                    killPedsUnder(c)
                }
                c.rail -> railStep(c, dt)
                c.kind == CarKind.POLICE && stars > 0 -> policeStep(c, dt)
                else -> drive(c, 0f, 0f, false, dt)
            }
        }
        val it = cars.iterator()
        while (it.hasNext()) {
            val c = it.next()
            val far = dist(c.x, c.y, px, py) > 1500f
            val isTarget = c === mission?.car
            if (isTarget || c === inCar) continue
            if (far || (c.wreck && c.wreckFor > 25f && dist(c.x, c.y, px, py) > 260f)) it.remove()
        }
    }

    private fun carBlocked(x: Float, y: Float, a: Float): Boolean {
        val ca = cos(a)
        val sa = sin(a)
        for (i in 0 until 4) {
            val along = if (i < 2) 14f else -14f
            val across = if (i % 2 == 0) 7f else -7f
            if (world.solidAt(x + ca * along - sa * across, y + sa * along + ca * across)) return true
        }
        return false
    }

    fun damageCar(c: Car, amount: Float) {
        if (c.wreck) return
        c.hp -= amount
        if (c.hp <= 0f) {
            c.hp = 0f
            c.speed = 0f
            c.rail = false
            c.wreckFor = 0f
            if (c.occupied) ejectFromWreck(c)
        }
    }

    private fun drive(c: Car, throttle: Float, steer: Float, handbrake: Boolean, dt: Float) {
        var accel = 0f
        if (throttle > 0.05f) {
            accel = if (c.speed < -5f) 460f else 260f * throttle
        } else if (throttle < -0.05f) {
            accel = if (c.speed > 5f) -560f * -throttle else if (c.speed > -REVERSE_MAX) -170f * -throttle else 0f
        }
        c.speed += accel * dt
        c.speed -= c.speed * 0.35f * dt
        if (handbrake) c.speed *= max(0f, 1f - 3.4f * dt)
        if (c.speed > c.topSpeed) c.speed = c.topSpeed
        if (abs(c.speed) < 3f && abs(throttle) < 0.05f) c.speed = 0f

        val sp = abs(c.speed)
        val grip = min(1f, sp / 70f)
        val rate = 2.7f - 1.3f * (sp / 280f)
        val dir = if (c.speed >= 0f) 1f else -1f
        val na = c.angle + steer * rate * grip * dir * dt * (if (handbrake) 1.5f else 1f)
        if (!carBlocked(c.x, c.y, na)) c.angle = na

        val nx = c.x + cos(c.angle) * c.speed * dt
        val ny = c.y + sin(c.angle) * c.speed * dt
        if (!carBlocked(nx, ny, c.angle)) {
            c.x = nx
            c.y = ny
        } else {
            val impact = abs(c.speed)
            if (!carBlocked(nx, c.y, c.angle)) {
                c.x = nx
                c.speed *= 0.82f
            } else if (!carBlocked(c.x, ny, c.angle)) {
                c.y = ny
                c.speed *= 0.82f
            } else {
                c.speed *= -0.25f
            }
            if (impact > 80f) {
                damageCar(c, (impact - 80f) * 0.1f)
                events.add(GameEvent.CRASH)
            }
        }
    }

    private fun killPedsUnder(c: Car) {
        if (abs(c.speed) < 70f) return
        for (p in peds) {
            if (p.alive && dist(p.x, p.y, c.x, c.y) < 17f) {
                killPed(p, true)
                c.speed *= 0.93f
            }
        }
    }

    private fun railStep(c: Car, dt: Float) {
        val s = world.tileSize
        val tx = floor(c.x / s).toInt()
        val ty = floor(c.y / s).toInt()
        val dx = World.DX[c.railDir]
        val dy = World.DY[c.railDir]
        c.angle += angleDiff(c.railDir * HALF_PI, c.angle) * min(1f, 8f * dt)

        // Stay in the right-hand lane.
        if (c.railDir % 2 == 0) {
            if (ty % 10 < 3) {
                val lane = (ty / 10 * 10 + (if (c.railDir == 0) 2.25f else 0.75f)) * s
                c.y += (lane - c.y) * min(1f, 6f * dt)
            }
        } else if (tx % 10 < 3) {
            val lane = (tx / 10 * 10 + (if (c.railDir == 1) 0.75f else 2.25f)) * s
            c.x += (lane - c.x) * min(1f, 6f * dt)
        }

        if (world.isIntersection(tx, ty)) {
            val bx = tx / 10 * 10
            val by = ty / 10 * 10
            val key = by * 100 + bx
            val cxw = (bx + 1.5f) * s
            val cyw = (by + 1.5f) * s
            if (c.decided != key && (c.x - cxw) * dx + (c.y - cyw) * dy >= 0f) {
                c.decided = key
                val options = ArrayList<Int>(3)
                for (d in intArrayOf(c.railDir, (c.railDir + 1) % 4, (c.railDir + 3) % 4)) {
                    if (world.isRoad(bx + 1 + World.DX[d] * 2, by + 1 + World.DY[d] * 2)) options.add(d)
                }
                c.railDir = if (options.isEmpty()) (c.railDir + 2) % 4 else options[rnd.nextInt(options.size)]
            }
        } else {
            c.decided = -1
            if (!world.isRoad(floor((c.x + dx * s * 0.8f) / s).toInt(), floor((c.y + dy * s * 0.8f) / s).toInt())) {
                c.railDir = (c.railDir + 2) % 4
            }
        }

        val blocked = blockedAhead(c, dx, dy)
        if (blocked) c.blockedFor += dt else c.blockedFor = 0f
        if (c.blockedFor > 7f && !world.isIntersection(tx, ty)) {
            c.railDir = (c.railDir + 2) % 4
            c.blockedFor = 0f
        }
        val target = if (blocked) 0f else 95f
        c.speed += (target - c.speed) * min(1f, (if (target < c.speed) 6f else 1.2f) * dt)
        c.x += World.DX[c.railDir] * c.speed * dt
        c.y += World.DY[c.railDir] * c.speed * dt
    }

    private fun blockedAhead(c: Car, dx: Int, dy: Int): Boolean {
        for (o in cars) {
            if (o === c) continue
            val rx = o.x - c.x
            val ry = o.y - c.y
            val along = rx * dx + ry * dy
            val across = abs(rx * dy - ry * dx)
            if (along > 0f && along < 62f && across < 22f) return true
        }
        if (inCar == null) {
            val rx = px - c.x
            val ry = py - c.y
            val along = rx * dx + ry * dy
            if (along > 0f && along < 50f && abs(rx * dy - ry * dx) < 18f) return true
        }
        for (p in peds) {
            if (!p.alive) continue
            val rx = p.x - c.x
            val ry = p.y - c.y
            val along = rx * dx + ry * dy
            if (along > 0f && along < 45f && abs(rx * dy - ry * dx) < 14f) return true
        }
        return false
    }

    private fun policeStep(c: Car, dt: Float) {
        val s = world.tileSize
        val d = dist(c.x, c.y, px, py)
        var tx = px
        var ty = py
        if (d > 70f) {
            val cx = floor(c.x / s).toInt()
            val cy = floor(c.y / s).toInt()
            if (cx in 0 until world.size && cy in 0 until world.size) {
                val here = flow[cy * world.size + cx]
                var best = here
                for (k in 0 until 4) {
                    val nx = cx + World.DX[k]
                    val ny = cy + World.DY[k]
                    if (nx < 0 || ny < 0 || nx >= world.size || ny >= world.size) continue
                    val v = flow[ny * world.size + nx]
                    if (v < best) {
                        best = v
                        tx = world.centerX(nx)
                        ty = world.centerY(ny)
                    }
                }
            }
        }
        val diff = angleDiff(atan2(ty - c.y, tx - c.x), c.angle)
        var throttle: Float
        var steer: Float
        if (c.reverseFor > 0f) {
            c.reverseFor -= dt
            throttle = -0.9f
            steer = if (diff > 0f) -1f else 1f
        } else if (abs(diff) > 2.4f && c.speed < 40f) {
            throttle = -0.8f
            steer = if (diff > 0f) -1f else 1f
        } else {
            throttle = if (d < 60f) 0.2f else 0.95f
            steer = (diff * 2.2f).coerceIn(-1f, 1f)
            if (abs(c.speed) < 8f && throttle > 0.5f) {
                c.stuck += dt
                if (c.stuck > 1.2f) {
                    c.stuck = 0f
                    c.reverseFor = 0.9f
                }
            } else {
                c.stuck = 0f
            }
        }
        var brake = false
        if (inCar == null && d < 55f) {
            throttle = 0f
            brake = true
        }
        drive(c, throttle, steer, brake, dt)

        if (stars >= 3 && d < 230f && c.shootCd <= 0f) {
            c.shootCd = 1.2f - 0.1f * stars
            val a = atan2(py - c.y, px - c.x) + (rnd.nextFloat() - 0.5f) * 0.35f
            bullets.add(Bullet(c.x, c.y, cos(a) * 480f, sin(a) * 480f, false))
        }
    }

    private fun resolveCarCollisions() {
        for (i in 0 until cars.size) {
            val a = cars[i]
            for (j in i + 1 until cars.size) {
                val b = cars[j]
                if (a.rail && b.rail) continue
                val dx = b.x - a.x
                val dy = b.y - a.y
                val r = a.radius + b.radius
                val d2 = dx * dx + dy * dy
                if (d2 >= r * r || d2 < 0.01f) continue
                val d = sqrt(d2)
                val ov = r - d
                val nx = dx / d
                val ny = dy / d
                val pa = if (a.wreck) 0f else if (b.wreck) 1f else 0.5f
                val pb = 1f - pa
                pushCar(a, -nx * ov * pa, -ny * ov * pa)
                pushCar(b, nx * ov * pb, ny * ov * pb)
                val rel = hypot(
                    cos(a.angle) * a.speed - cos(b.angle) * b.speed,
                    sin(a.angle) * a.speed - sin(b.angle) * b.speed,
                )
                if (rel > 40f) {
                    a.rail = false
                    b.rail = false
                }
                if (rel > 60f) {
                    val dmg = (rel - 60f) * 0.1f
                    damageCar(a, dmg)
                    damageCar(b, dmg)
                    a.speed *= 0.6f
                    b.speed *= 0.6f
                    events.add(GameEvent.CRASH)
                }
            }
        }
    }

    private fun pushCar(c: Car, dx: Float, dy: Float) {
        if (dx == 0f && dy == 0f) return
        if (!carBlocked(c.x + dx, c.y + dy, c.angle)) {
            c.x += dx
            c.y += dy
        }
    }

    // ------------------------------------------------------------------ pedestrians

    private fun updatePeds(dt: Float) {
        val driver = inCar
        val it = peds.iterator()
        while (it.hasNext()) {
            val p = it.next()
            if (!p.alive) {
                it.remove()
                continue
            }
            if (driver != null && abs(driver.speed) > 60f && dist(p.x, p.y, driver.x, driver.y) < 110f) {
                scare(p, driver.x, driver.y, 2f)
            }
            val fleeing = p.flee > 0f
            if (fleeing) {
                p.flee -= dt
                p.dir = atan2(p.y - p.fleeY, p.x - p.fleeX)
            } else {
                p.timer -= dt
                if (p.timer <= 0f) {
                    p.dir = rnd.nextFloat() * 2f * PI_F
                    p.timer = 2f + rnd.nextFloat() * 4f
                }
            }
            val sp = if (fleeing) 85f else 30f
            val nx = p.x + cos(p.dir) * sp * dt
            val ny = p.y + sin(p.dir) * sp * dt
            val t = world.tileAt(nx, ny)
            val ok = if (fleeing) !t.solid else (t == Tile.SIDEWALK || t == Tile.PARK)
            if (ok) {
                p.x = nx
                p.y = ny
            } else {
                p.dir = rnd.nextFloat() * 2f * PI_F
                p.timer = 1f
            }
            if (dist(p.x, p.y, px, py) > 1000f) it.remove()
        }
    }

    private fun killPed(p: Ped, byPlayer: Boolean) {
        if (!p.alive) return
        p.alive = false
        kills++
        pickups.add(Pickup(p.x, p.y, 10 + rnd.nextInt(21)))
        events.add(GameEvent.HIT)
        for (o in peds) if (o.alive && dist(o.x, o.y, p.x, p.y) < 250f) scare(o, p.x, p.y, 4f)
        if (byPlayer) addHeat(20f)
    }

    // ------------------------------------------------------------------ bullets

    private fun updateBullets(dt: Float) {
        val it = bullets.iterator()
        while (it.hasNext()) {
            val b = it.next()
            b.life -= dt
            var dead = b.life <= 0f
            for (k in 0 until 2) {
                if (dead) break
                b.x += b.vx * dt * 0.5f
                b.y += b.vy * dt * 0.5f
                if (world.solidAt(b.x, b.y)) {
                    dead = true
                    break
                }
                dead = if (b.fromPlayer) hitByPlayerBullet(b) else hitByPoliceBullet(b)
            }
            if (dead) it.remove()
        }
    }

    private fun hitByPlayerBullet(b: Bullet): Boolean {
        for (p in peds) {
            if (p.alive && dist(p.x, p.y, b.x, b.y) < 10f) {
                killPed(p, true)
                return true
            }
        }
        for (c in cars) {
            if (c === inCar || c.wreck) continue
            if (dist(c.x, c.y, b.x, b.y) < 16f) {
                damageCar(c, 12f)
                c.rail = false
                events.add(GameEvent.HIT)
                addHeat(if (c.kind == CarKind.POLICE) 30f else 6f)
                return true
            }
        }
        return false
    }

    private fun hitByPoliceBullet(b: Bullet): Boolean {
        val c = inCar
        if (c != null) {
            if (dist(c.x, c.y, b.x, b.y) < 16f) {
                damageCar(c, 4f)
                events.add(GameEvent.HIT)
                return true
            }
        } else if (dist(px, py, b.x, b.y) < 10f) {
            hp -= 6f
            events.add(GameEvent.HIT)
            if (hp <= 0f) wasted()
            return true
        }
        return false
    }

    // ------------------------------------------------------------------ cash

    private fun updatePickups() {
        val it = pickups.iterator()
        while (it.hasNext()) {
            val p = it.next()
            if (dist(p.x, p.y, px, py) < 20f) {
                cash += p.amount
                events.add(GameEvent.CASH)
                it.remove()
            }
        }
    }

    // ------------------------------------------------------------------ police

    private fun hasWitness(): Boolean {
        if (stars > 0) return true
        for (p in peds) if (p.alive && dist(p.x, p.y, px, py) < 280f) return true
        for (c in cars) if (c.kind == CarKind.POLICE && !c.wreck && dist(c.x, c.y, px, py) < 500f) return true
        return false
    }

    fun addHeat(amount: Float) {
        if (!hasWitness()) return
        val before = stars
        heat = min(heat + amount, 230f)
        if (stars > before) {
            events.add(GameEvent.WANTED)
            say("Wanted level up", 2f)
        }
    }

    private fun updateWanted(dt: Float) {
        val s = stars
        var nearest = Float.MAX_VALUE
        var count = 0
        for (c in cars) {
            if (c.kind != CarKind.POLICE || c.wreck) continue
            count++
            nearest = min(nearest, dist(c.x, c.y, px, py))
        }
        val decay = when {
            s == 0 -> 3f
            count > 0 && nearest > 420f -> 7f
            else -> 0.4f
        }
        heat = max(0f, heat - decay * dt)

        if (s == 0) {
            val it = cars.iterator()
            while (it.hasNext()) {
                val c = it.next()
                if (c.kind == CarKind.POLICE && c !== inCar && dist(c.x, c.y, px, py) > 380f) it.remove()
            }
            bustedFor = 0f
            return
        }

        val want = min(1 + s, 5)
        spawnPoliceTimer -= dt
        if (count < want && spawnPoliceTimer <= 0f) {
            spawnPoliceTimer = 2.5f
            spawnPolice()
        }

        // Caught: a cop right next to you while you are on foot or have stopped.
        val still = inCar == null || abs(inCar!!.speed) < 30f
        if (nearest < 48f && still) bustedFor += dt else bustedFor = max(0f, bustedFor - dt * 2f)
        if (bustedFor >= BUST_TIME) busted()
    }

    private fun spawnPolice() {
        for (i in 0 until 30) {
            val idx = world.roadTiles[rnd.nextInt(world.roadTiles.size)]
            val x = world.centerX(idx % world.size)
            val y = world.centerY(idx / world.size)
            val d = dist(x, y, px, py)
            if (d < 450f || d > 800f) continue
            val c = Car(x, y, rnd.nextInt(4) * HALF_PI, CarKind.POLICE, POLICE_COLOR)
            c.topSpeed = 245f
            c.hp = 90f
            cars.add(c)
            return
        }
    }

    private fun wasted() {
        overlay = Overlay.WASTED
        overlayTimer = 2.6f
        cash -= cash / 5
        events.add(GameEvent.WASTED)
    }

    private fun busted() {
        overlay = Overlay.BUSTED
        overlayTimer = 2.6f
        cash -= cash * 3 / 10
        events.add(GameEvent.BUSTED)
    }

    private fun respawn() {
        inCar?.occupied = false
        inCar = null
        px = world.centerX(START_TILE)
        py = world.centerY(START_TILE)
        hp = 100f
        heat = 0f
        bustedFor = 0f
        overlay = Overlay.NONE
        cars.removeAll { it.kind == CarKind.POLICE }
        val m = mission
        if (m != null && m.stage > 0) failMission("Job cancelled")
    }

    // ------------------------------------------------------------------ jobs

    private fun markerOf(m: Mission): FloatArray = when {
        m.stage == 0 -> floatArrayOf(m.offerX, m.offerY)
        m.type == MissionType.COURIER && m.stage == 1 -> floatArrayOf(m.pickupX, m.pickupY)
        m.type == MissionType.COURIER -> floatArrayOf(m.dropX, m.dropY)
        m.stage == 1 -> floatArrayOf(m.car!!.x, m.car.y)
        else -> floatArrayOf(m.dropX, m.dropY)
    }

    /** Where the current job wants you to go, or null when there is no job. */
    fun marker(): FloatArray? = mission?.let { markerOf(it) }

    private fun failMission(text: String) {
        val m = mission ?: return
        val car = m.car
        if (car != null && car !== inCar) cars.remove(car)
        mission = null
        missionCooldown = 6f
        events.add(GameEvent.MISSION_FAIL)
        say(text)
    }

    private fun completeMission() {
        val m = mission ?: return
        cash += m.reward
        missionsDone++
        val car = m.car
        if (car != null) {
            if (car === inCar) {
                car.occupied = false
                inCar = null
                px = car.x
                py = car.y
            }
            cars.remove(car)
        }
        mission = null
        missionCooldown = 5f
        events.add(GameEvent.MISSION_DONE)
        say("Job done: +$" + m.reward, 4f)
    }

    private fun updateMission(dt: Float) {
        val m = mission
        if (m == null) {
            missionCooldown -= dt
            if (missionCooldown <= 0f) newMission()
            return
        }
        val mk = markerOf(m)
        val near = dist(mk[0], mk[1], px, py) < MARKER_RADIUS
        if (m.stage == 0) {
            if (near) {
                m.stage = 1
                events.add(GameEvent.MISSION_START)
                say(if (m.type == MissionType.COURIER) "Pick up the package" else "Steal the gold car", 4f)
            }
            return
        }
        m.timer -= dt
        if (m.timer <= 0f) {
            failMission("Time is up")
            return
        }
        if (m.type == MissionType.COURIER) {
            if (m.stage == 1 && near) {
                m.stage = 2
                say("Got it. Deliver it before time runs out", 4f)
            } else if (m.stage == 2 && near) {
                completeMission()
            }
        } else {
            val car = m.car!!
            if (car.wreck) {
                failMission("The car was wrecked")
                return
            }
            if (m.stage == 1 && inCar === car) {
                m.stage = 2
                say("Take it to the garage", 4f)
            } else if (m.stage == 2) {
                if (inCar !== car) {
                    if (toastTimer <= 0f) say("Get back in the gold car", 2f)
                } else if (near) {
                    completeMission()
                }
            }
        }
    }

    private fun randomRoadPoint(fromX: Float, fromY: Float, minD: Float, maxD: Float, straightOnly: Boolean = false): FloatArray {
        var fx = 0f
        var fy = 0f
        for (i in 0 until 80) {
            val idx = world.roadTiles[rnd.nextInt(world.roadTiles.size)]
            val tx = idx % world.size
            val ty = idx / world.size
            if (straightOnly && world.isIntersection(tx, ty)) continue
            val x = world.centerX(tx)
            val y = world.centerY(ty)
            fx = x
            fy = y
            val d = dist(x, y, fromX, fromY)
            if (d in minD..maxD) return floatArrayOf(x, y)
        }
        return floatArrayOf(fx, fy)
    }

    private fun newMission() {
        val offer = randomRoadPoint(px, py, 320f, 1000f)
        if (rnd.nextBoolean()) {
            val pick = randomRoadPoint(offer[0], offer[1], 500f, 1400f)
            val drop = randomRoadPoint(pick[0], pick[1], 500f, 1400f)
            val total = dist(px, py, offer[0], offer[1]) + dist(offer[0], offer[1], pick[0], pick[1]) + dist(pick[0], pick[1], drop[0], drop[1])
            val reward = (60 + total / 40f * 6f).toInt() / 5 * 5
            mission = Mission(MissionType.COURIER, offer[0], offer[1], pick[0], pick[1], drop[0], drop[1], reward, total / 100f + 20f, null)
        } else {
            val spot = randomRoadPoint(offer[0], offer[1], 400f, 1100f, true)
            val garage = randomRoadPoint(spot[0], spot[1], 600f, 1500f)
            val car = Car(spot[0], spot[1], rnd.nextInt(4) * HALF_PI, CarKind.TARGET, GOLD)
            car.topSpeed = 290f
            cars.add(car)
            val total = dist(px, py, offer[0], offer[1]) + dist(offer[0], offer[1], spot[0], spot[1]) + dist(spot[0], spot[1], garage[0], garage[1])
            val reward = (140 + total / 40f * 7f).toInt() / 5 * 5
            mission = Mission(MissionType.STEAL, offer[0], offer[1], spot[0], spot[1], garage[0], garage[1], reward, total / 110f + 25f, car)
        }
        say("New job on the map", 3f)
    }

    // ------------------------------------------------------------------ spawning

    private fun spawning(dt: Float) {
        spawnCarTimer -= dt
        if (spawnCarTimer <= 0f) {
            spawnCarTimer = 0.5f
            var n = 0
            for (c in cars) if (c.kind == CarKind.CIVILIAN) n++
            if (n < 24) spawnCivilian(600f, 1100f)
        }
        spawnPedTimer -= dt
        if (spawnPedTimer <= 0f) {
            spawnPedTimer = 0.4f
            if (peds.size < 28) spawnPed(300f, 750f)
        }
        spawnPickupTimer -= dt
        if (spawnPickupTimer <= 0f) {
            spawnPickupTimer = 1.5f
            if (pickups.size < 16) spawnPickup(150f, 800f)
        }
    }

    private fun spawnCivilian(minD: Float, maxD: Float) {
        val s = world.tileSize
        for (i in 0 until 40) {
            val idx = world.roadTiles[rnd.nextInt(world.roadTiles.size)]
            val tx = idx % world.size
            val ty = idx / world.size
            val horizontal = ty % 10 < 3 && tx % 10 >= 3
            val vertical = tx % 10 < 3 && ty % 10 >= 3
            if (!horizontal && !vertical) continue
            val dir = if (horizontal) (if (rnd.nextBoolean()) 0 else 2) else (if (rnd.nextBoolean()) 1 else 3)
            val x: Float
            val y: Float
            if (horizontal) {
                x = world.centerX(tx)
                y = (ty / 10 * 10 + (if (dir == 0) 2.25f else 0.75f)) * s
            } else {
                x = (tx / 10 * 10 + (if (dir == 1) 0.75f else 2.25f)) * s
                y = world.centerY(ty)
            }
            val d = dist(x, y, px, py)
            if (d < minD || d > maxD) continue
            if (cars.any { dist(it.x, it.y, x, y) < 50f }) continue
            val c = Car(x, y, dir * HALF_PI, CarKind.CIVILIAN, COLORS[rnd.nextInt(COLORS.size)])
            c.rail = true
            c.railDir = dir
            c.speed = 95f
            c.topSpeed = 150f
            cars.add(c)
            return
        }
    }

    private fun spawnPed(minD: Float, maxD: Float) {
        for (i in 0 until 30) {
            val idx = world.sidewalkTiles[rnd.nextInt(world.sidewalkTiles.size)]
            val x = world.centerX(idx % world.size)
            val y = world.centerY(idx / world.size)
            val d = dist(x, y, px, py)
            if (d < minD || d > maxD) continue
            val p = Ped(x, y, PED_COLORS[rnd.nextInt(PED_COLORS.size)])
            p.dir = rnd.nextFloat() * 2f * PI_F
            p.timer = 1f + rnd.nextFloat() * 3f
            peds.add(p)
            return
        }
    }

    private fun spawnPickup(minD: Float, maxD: Float) {
        for (i in 0 until 30) {
            val idx = world.sidewalkTiles[rnd.nextInt(world.sidewalkTiles.size)]
            val x = world.centerX(idx % world.size)
            val y = world.centerY(idx / world.size)
            val d = dist(x, y, px, py)
            if (d < minD || d > maxD) continue
            pickups.add(Pickup(x, y, 25))
            return
        }
    }

    companion object {
        const val START_TILE = 41
        const val PLAYER_SPEED = 115f
        const val BULLET_SPEED = 620f
        const val ENTER_RANGE = 46f
        const val MARKER_RADIUS = 36f
        const val REVERSE_MAX = 90f
        const val BUST_TIME = 1.6f
        val STAR_AT = floatArrayOf(15f, 45f, 85f, 135f, 195f)

        val COLORS = intArrayOf(
            0xFFE8473B.toInt(), 0xFF3B82E8.toInt(), 0xFFEDEDED.toInt(), 0xFF4CAF6A.toInt(),
            0xFFF28C38.toInt(), 0xFF8E5BD6.toInt(), 0xFF2B2F36.toInt(), 0xFFD8C34A.toInt(),
        )
        val PED_COLORS = intArrayOf(
            0xFFE0B48A.toInt(), 0xFFB07A55.toInt(), 0xFF7A5238.toInt(), 0xFFF1CDA8.toInt(),
        )
        val POLICE_COLOR = 0xFFF4F6FA.toInt()
        val GOLD = 0xFFF2C14E.toInt()
    }
}

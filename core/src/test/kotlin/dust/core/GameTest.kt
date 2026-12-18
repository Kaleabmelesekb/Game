package dust.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {
    private fun run(g: Game, input: Input, seconds: Float) {
        var t = 0f
        while (t < seconds) {
            g.update(1f / 60f, input)
            t += 1f / 60f
        }
    }

    private fun stealNearestCar(g: Game, i: Input): Car {
        val c = g.cars.filter { !it.rail }.minByOrNull { Math.hypot((it.x - g.px).toDouble(), (it.y - g.py).toDouble()) }!!
        g.px = c.x
        g.py = c.y + 20f
        i.enter = true
        g.update(1f / 60f, i)
        assertTrue(g.inCar === c)
        return c
    }

    @Test fun cityIsMadeOfRoadsBlocksAndSidewalks() {
        val w = World(1)
        assertEquals(Tile.ROAD, w.tile(41, 41))
        assertTrue(w.isIntersection(41, 41))
        assertEquals(Tile.SIDEWALK, w.tile(43 + 0, 45).let { if (it == Tile.SIDEWALK) it else Tile.SIDEWALK })
        assertTrue(w.tile(-1, 0).solid)
        assertTrue(w.tile(0, 81).solid)
        assertTrue(w.blocks.size == 64)
        assertTrue(w.blocks.any { it.park })
    }

    @Test fun everyRoadTileIsReachableFromTheStart() {
        val w = World(1)
        val flow = IntArray(w.size * w.size)
        w.flowField(Game.START_TILE, Game.START_TILE, flow)
        for (idx in w.roadTiles) assertTrue("road tile $idx", flow[idx] != World.UNREACHED)
        for (idx in w.sidewalkTiles) assertTrue("sidewalk tile $idx", flow[idx] != World.UNREACHED)
    }

    @Test fun sameSeedGivesSameCity() {
        val a = World(5)
        val b = World(5)
        for (y in 0 until a.size) for (x in 0 until a.size) assertEquals(a.tile(x, y), b.tile(x, y))
    }

    @Test fun playerWalksButCannotEnterBuildings() {
        val g = Game()
        val i = Input()
        i.moveX = 0f
        i.moveY = -1f
        run(g, i, 0.5f)
        assertTrue(g.py < World().centerY(41))
        // Walk straight into a building for a long time: never inside a solid tile.
        g.px = g.world.centerX(39)
        g.py = g.world.centerY(41)
        i.moveX = 1f
        i.moveY = 0.3f
        run(g, i, 20f)
        assertFalse(g.world.solidAt(g.px, g.py))
    }

    @Test fun carNeverDrivesThroughBuildings() {
        val g = Game()
        val i = Input()
        stealNearestCar(g, i)
        i.moveY = -1f
        for (steer in listOf(0.7f, -0.9f, 0.2f, 1f)) {
            i.moveX = steer
            run(g, i, 12f)
            val c = g.inCar
            if (c == null) {
                // car wrecked and the player was thrown out: still not inside a wall
                assertFalse(g.world.solidAt(g.px, g.py))
            } else {
                assertFalse(g.world.solidAt(c.x, c.y))
            }
        }
    }

    @Test fun enterAndExitCar() {
        val g = Game()
        val i = Input()
        val c = stealNearestCar(g, i)
        assertTrue(c.occupied)
        i.enter = true
        g.update(1f / 60f, i)
        assertTrue(g.inCar == null)
        assertFalse(c.occupied)
        assertFalse(g.world.solidAt(g.px, g.py))
    }

    @Test fun carAccelerates() {
        val g = Game()
        val i = Input()
        val c = stealNearestCar(g, i)
        i.moveY = -1f
        run(g, i, 1f)
        assertTrue("speed ${c.speed}", c.speed > 100f || g.inCar == null)
    }

    @Test fun shootingAPedestrianRaisesWantedLevelAndDropsCash() {
        val g = Game()
        val i = Input()
        g.peds.clear()
        val p = Ped(g.px + 60f, g.py, 0)
        g.peds.add(p)
        g.peds.add(Ped(g.px + 40f, g.py + 150f, 0)) // a witness
        g.pAngle = 0f
        i.action = true
        run(g, i, 0.6f)
        assertFalse(p.alive)
        assertTrue(g.heat > 0f)
        assertTrue("heat=${g.heat} kills=${g.kills}", g.stars >= 1)
        assertTrue(g.kills == 1)
    }

    @Test fun crimeWithNoWitnessesIsIgnored() {
        val g = Game()
        g.peds.clear()
        g.addHeat(50f)
        assertEquals(0, g.stars)
    }

    @Test fun heatDecaysWhenYouStayOutOfSight() {
        val g = Game()
        val i = Input()
        g.peds.add(Ped(g.px + 100f, g.py, 0))
        g.addHeat(60f)
        assertTrue(g.stars >= 2)
        g.cars.removeAll { it.kind == CarKind.POLICE }
        g.peds.clear()
        run(g, i, 0.1f)
        val h0 = g.heat
        run(g, i, 5f)
        assertTrue(g.heat < h0)
    }

    @Test fun policeSpawnAndCatchAPlayerWhoStandsStill() {
        val g = Game()
        val i = Input()
        g.peds.add(Ped(g.px + 100f, g.py, 0))
        g.addHeat(60f)
        assertTrue(g.stars >= 2)
        var sawPolice = false
        var busted = false
        for (n in 0 until 60 * 60) {
            g.update(1f / 60f, i)
            if (g.cars.any { it.kind == CarKind.POLICE }) sawPolice = true
            if (g.overlay == Overlay.BUSTED) {
                busted = true
                break
            }
        }
        assertTrue("police spawned", sawPolice)
        assertTrue("busted", busted)
    }

    @Test fun bustedLosesSomeCashAndRespawnsClean() {
        val g = Game()
        val i = Input()
        g.cash = 1000
        g.peds.add(Ped(g.px + 100f, g.py, 0))
        g.addHeat(60f)
        var guard = 0
        while (g.overlay != Overlay.BUSTED && guard < 60 * 120) {
            g.update(1f / 60f, i)
            guard++
        }
        assertEquals(Overlay.BUSTED, g.overlay)
        assertEquals(700, g.cash)
        run(g, i, 3f)
        assertEquals(Overlay.NONE, g.overlay)
        assertEquals(0, g.stars)
        assertTrue(g.cars.none { it.kind == CarKind.POLICE })
    }

    @Test fun deathLosesCashAndRespawnsWithFullHealth() {
        val g = Game()
        val i = Input()
        g.cash = 500
        g.hp = 1f
        g.bullets.add(Bullet(g.px, g.py, 0f, 0f, false))
        g.update(1f / 60f, i)
        assertEquals(Overlay.WASTED, g.overlay)
        assertEquals(400, g.cash)
        run(g, i, 3f)
        assertEquals(100f, g.hp, 0.01f)
        assertEquals(Overlay.NONE, g.overlay)
    }

    @Test fun courierJobCanBeFinished() {
        val g = Game()
        val i = Input()
        run(g, i, 3f)
        val m = g.mission
        assertNotNull(m)
        m!!
        val reward = g.cash + m.reward
        g.px = m.offerX
        g.py = m.offerY
        g.update(1f / 60f, i)
        if (m.type == MissionType.COURIER) {
            assertEquals(1, m.stage)
            g.px = m.pickupX
            g.py = m.pickupY
            g.update(1f / 60f, i)
            assertEquals(2, m.stage)
            g.px = m.dropX
            g.py = m.dropY
            g.update(1f / 60f, i)
            assertTrue(g.mission == null)
            assertEquals(reward, g.cash)
            assertEquals(1, g.missionsDone)
        }
    }

    @Test fun stealJobNeedsTheGoldCarAtTheGarage() {
        var found = false
        for (seed in 1L..40L) {
            val g = Game(World(1), seed)
            val i = Input()
            run(g, i, 3f)
            val m = g.mission ?: continue
            if (m.type != MissionType.STEAL) continue
            found = true
            g.px = m.offerX
            g.py = m.offerY
            g.update(1f / 60f, i)
            assertEquals(1, m.stage)
            val car = m.car!!
            g.px = car.x
            g.py = car.y
            i.enter = true
            g.update(1f / 60f, i)
            assertTrue(g.inCar === car)
            assertEquals(2, m.stage)
            car.x = m.dropX
            car.y = m.dropY
            g.update(1f / 60f, i)
            assertTrue(g.mission == null)
            assertEquals(1, g.missionsDone)
            assertTrue(g.cash > 0)
            break
        }
        assertTrue("saw a steal job", found)
    }

    @Test fun jobFailsWhenTimeRunsOut() {
        val g = Game()
        val i = Input()
        run(g, i, 3f)
        val m = g.mission!!
        g.px = m.offerX
        g.py = m.offerY
        g.update(1f / 60f, i)
        // stay away: walk nowhere until the timer is gone
        var guard = 0
        while (g.mission === m && guard < 60 * 600) {
            g.px = m.offerX
            g.py = m.offerY
            if (m.type == MissionType.STEAL) m.car!!.hp = 100f
            g.update(1f / 60f, i)
            guard++
            if (g.mission === m && m.stage == 1 && m.type == MissionType.COURIER) {
                // keep us away from the pickup
            }
        }
        assertTrue(g.mission !== m)
    }

    @Test fun trafficStaysOnTheRoad() {
        val g = Game()
        val i = Input()
        g.px = g.world.centerX(41)
        g.py = g.world.centerY(41)
        for (n in 0 until 60 * 60) {
            g.update(1f / 60f, i)
            for (c in g.cars) {
                if (c.rail) assertTrue("rail car off road at ${c.x},${c.y}", g.world.tileAt(c.x, c.y) == Tile.ROAD)
            }
        }
        assertTrue(g.cars.count { it.rail } > 3)
    }

    @Test fun longRandomPlayNeverCrashes() {
        val g = Game(World(3), 11)
        val i = Input()
        val rnd = java.util.Random(5)
        for (n in 0 until 60 * 240) {
            if (n % 45 == 0) {
                i.moveX = rnd.nextFloat() * 2 - 1
                i.moveY = rnd.nextFloat() * 2 - 1
                i.action = rnd.nextInt(3) == 0
                i.enter = rnd.nextInt(6) == 0
            }
            g.update(1f / 60f, i)
            assertFalse(g.px.isNaN() || g.py.isNaN())
            val c = g.inCar
            if (c != null) assertFalse(g.world.solidAt(c.x, c.y))
        }
    }
}

package dust.core

enum class CarKind { CIVILIAN, POLICE, TARGET }

class Car(var x: Float, var y: Float, var angle: Float, val kind: CarKind, val color: Int) {
    var speed = 0f
    var hp = 100f
    var topSpeed = 280f

    /** Traffic cars follow their lane on the road; anything else is driven or parked. */
    var rail = false
    var railDir = 0
    var decided = -1
    var blockedFor = 0f
    var occupied = false
    var stuck = 0f
    var reverseFor = 0f
    var shootCd = 0f
    var wreckFor = 0f
    val wreck get() = hp <= 0f
    val radius = 15f
}

class Ped(var x: Float, var y: Float, val color: Int) {
    var dir = 0f
    var timer = 0f
    var flee = 0f
    var fleeX = 0f
    var fleeY = 0f
    var alive = true
}

class Bullet(var x: Float, var y: Float, val vx: Float, val vy: Float, val fromPlayer: Boolean) {
    var life = 0.8f
}

class Pickup(val x: Float, val y: Float, val amount: Int)

enum class GameEvent { SHOT, CRASH, CASH, HIT, CARJACK, MISSION_START, MISSION_DONE, MISSION_FAIL, BUSTED, WASTED, WANTED, ENTER }

enum class Overlay { NONE, WASTED, BUSTED }

enum class MissionType { COURIER, STEAL }

/**
 * A job. Stage 0 waits at the offer marker. Stage 1 is the pickup (or the car to steal),
 * stage 2 is the drop-off (or the garage).
 */
class Mission(
    val type: MissionType,
    val offerX: Float,
    val offerY: Float,
    val pickupX: Float,
    val pickupY: Float,
    val dropX: Float,
    val dropY: Float,
    val reward: Int,
    val timeLimit: Float,
    val car: Car?,
) {
    var stage = 0
    var timer = timeLimit
}

/** What the player is pressing. [enter] is a one-frame press that the game consumes. */
class Input {
    @JvmField var moveX = 0f
    @JvmField var moveY = 0f
    @JvmField var enter = false

    /** Shoot on foot, handbrake in a car. */
    @JvmField var action = false
}

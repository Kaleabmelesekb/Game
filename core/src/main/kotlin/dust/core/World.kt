package dust.core

import kotlin.math.floor

enum class Tile(val solid: Boolean) {
    ROAD(false),
    SIDEWALK(false),
    BUILDING(true),
    PARK(false),
}

/** One city block: a 5x5 square of buildings or a park, inside a ring of sidewalk. */
class Block(val tx0: Int, val ty0: Int, val tx1: Int, val ty1: Int, val park: Boolean, val shade: Int)

/**
 * The city: an 81x81 tile grid. Every 10 tiles there is a 3-tile road, then a sidewalk ring
 * around a 5x5 block. Fully deterministic from the seed.
 */
class World(val seed: Long = 1L) {
    val size = 81
    val tileSize = 40f
    val worldSize get() = size * tileSize

    private val tiles = Array(size * size) { Tile.BUILDING }
    val blocks = ArrayList<Block>()
    val roadTiles = ArrayList<Int>()
    val sidewalkTiles = ArrayList<Int>()

    init {
        val rnd = java.util.Random(seed)
        val per = (size - 1) / 10
        val parkAt = HashSet<Int>()
        for (by in 0 until per) for (bx in 0 until per) if (rnd.nextInt(7) == 0) parkAt.add(by * per + bx)
        for (by in 0 until per) {
            for (bx in 0 until per) {
                blocks.add(
                    Block(
                        bx * 10 + 4, by * 10 + 4, bx * 10 + 8, by * 10 + 8,
                        parkAt.contains(by * per + bx), rnd.nextInt(6),
                    ),
                )
            }
        }
        for (y in 0 until size) {
            for (x in 0 until size) {
                val lx = x % 10
                val ly = y % 10
                val bx = x / 10
                val by = y / 10
                val t = when {
                    lx < 3 || ly < 3 -> Tile.ROAD
                    lx == 3 || lx == 9 || ly == 3 || ly == 9 -> Tile.SIDEWALK
                    else -> if (parkAt.contains(by * per + bx)) Tile.PARK else Tile.BUILDING
                }
                tiles[y * size + x] = t
                if (t == Tile.ROAD) roadTiles.add(y * size + x)
                if (t == Tile.SIDEWALK) sidewalkTiles.add(y * size + x)
            }
        }
    }

    fun tile(tx: Int, ty: Int): Tile =
        if (tx < 0 || ty < 0 || tx >= size || ty >= size) Tile.BUILDING else tiles[ty * size + tx]

    fun tileAt(x: Float, y: Float): Tile = tile(floor(x / tileSize).toInt(), floor(y / tileSize).toInt())

    fun solidAt(x: Float, y: Float): Boolean = tileAt(x, y).solid

    fun isRoad(tx: Int, ty: Int) = tile(tx, ty) == Tile.ROAD

    /** True on the 3x3 crossing of two roads. */
    fun isIntersection(tx: Int, ty: Int) = tile(tx, ty) == Tile.ROAD && tx % 10 < 3 && ty % 10 < 3

    fun centerX(tx: Int) = (tx + 0.5f) * tileSize
    fun centerY(ty: Int) = (ty + 0.5f) * tileSize

    /**
     * Walking distance (in tiles) from every tile to the goal over open tiles, for chasing cars.
     * Solid tiles and unreachable tiles hold [UNREACHED].
     */
    fun flowField(goalTx: Int, goalTy: Int, out: IntArray) {
        java.util.Arrays.fill(out, UNREACHED)
        if (tile(goalTx, goalTy).solid) return
        val queue = IntArray(size * size)
        var head = 0
        var tail = 0
        out[goalTy * size + goalTx] = 0
        queue[tail++] = goalTy * size + goalTx
        while (head < tail) {
            val cur = queue[head++]
            val cx = cur % size
            val cy = cur / size
            val d = out[cur] + 1
            for (k in 0 until 4) {
                val nx = cx + DX[k]
                val ny = cy + DY[k]
                if (nx < 0 || ny < 0 || nx >= size || ny >= size) continue
                val ni = ny * size + nx
                if (tiles[ni].solid || out[ni] != UNREACHED) continue
                out[ni] = d
                queue[tail++] = ni
            }
        }
    }

    companion object {
        const val UNREACHED = Int.MAX_VALUE
        val DX = intArrayOf(1, 0, -1, 0)
        val DY = intArrayOf(0, 1, 0, -1)
    }
}

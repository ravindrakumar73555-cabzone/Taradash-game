package com.example.game

import com.example.audio.MusicTrack

enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0)
}

enum class WorldId(val index: Int, val musicTrack: MusicTrack) {
    SUNNY_MEADOW(1, MusicTrack.SUNNY_MEADOW),
    CORAL_LAGOON(2, MusicTrack.CORAL_LAGOON),
    STARLIGHT_CITADEL(3, MusicTrack.STARLIGHT_CITADEL)
}

enum class TileType {
    FLOOR,
    WALL,
    CRACK_BLOCK,
    SWITCH,
    GATE_CORAL, // Solid when switchOn == false
    GATE_MINT,  // Solid when switchOn == true
    MIRROR_SLASH,      // '/'
    MIRROR_BACKSLASH,  // '\'
    TELEPORT_A,
    TELEPORT_B,
    PLATE,
    SPIKE_PULSE,
    PORTAL
}

data class GridPos(val x: Int, val y: Int)

data class PatrolBugDef(
    val waypoints: List<GridPos>,
    val tilesPerSecond: Float,
    val startPhase: Float = 0f
)

data class LevelDef(
    val number: Int,
    val world: WorldId,
    val title: String,
    val tip: String,
    val gridLines: List<String>,
    val parMoves: Int,
    val threeStarSeconds: Int,
    val difficulty: Int, // 1..5
    val bugs: List<PatrolBugDef> = emptyList(),
    val spikePeriodSec: Float = 2.8f
) {
    val height: Int = gridLines.size
    val width: Int = gridLines.first().length
}

data class DashTrailPoint(
    val x: Float,
    val y: Float,
    val life: Float
)

data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val colorArgb: Long,
    val life: Float,
    val maxLife: Float,
    val isStar: Boolean = false
)

data class FloatingPopup(
    val text: String,
    val x: Float,
    val y: Float,
    val colorArgb: Long,
    val life: Float,
    val maxLife: Float
)

data class Shockwave(
    val x: Float,
    val y: Float,
    val radius: Float,
    val maxRadius: Float,
    val colorArgb: Long,
    val life: Float
)

data class ActiveBug(
    val def: PatrolBugDef,
    val x: Float,
    val y: Float,
    val facingX: Float,
    val progress: Float
)

enum class GamePhase {
    PLAYING,
    WON,
    LOST
}

data class GameSnapshot(
    val level: LevelDef,
    val tiles: List<TileType>,
    val gems: Set<GridPos>,
    val totalGems: Int,
    val crates: Set<GridPos>,
    val plates: Set<GridPos>,
    val switchOn: Boolean,
    val portalPos: GridPos,
    val playerGrid: GridPos,
    val playerVisualX: Float,
    val playerVisualY: Float,
    val playerFacing: Direction,
    val isDashing: Boolean,
    val squashX: Float,
    val squashY: Float,
    val bugs: List<ActiveBug>,
    val spikeState: Float, // 0..1 within cycle; armed when >= 0.65
    val moves: Int,
    val score: Int,
    val combo: Int,
    val comboTimer: Float,
    val elapsedMs: Long,
    val phase: GamePhase,
    val starsEarned: Int,
    val portalUnlocked: Boolean,
    val hintDirection: Direction?,
    val hintUsed: Boolean,
    val shakeIntensity: Float,
    val trail: List<DashTrailPoint>,
    val particles: List<Particle>,
    val popups: List<FloatingPopup>,
    val shockwaves: List<Shockwave>,
    val tickTimeSec: Float
) {
    fun tileAt(x: Int, y: Int): TileType {
        if (x < 0 || y < 0 || x >= level.width || y >= level.height) return TileType.WALL
        return tiles[y * level.width + x]
    }

    val collectedGems: Int get() = totalGems - gems.size
    val spikesArmed: Boolean get() = spikeState >= 0.66f
    val spikesWarning: Boolean get() = spikeState in 0.44f..0.66f
}

/** Pure immutable board state used by the BFS LevelSolver for verification and in-game hints. */
data class SolverState(
    val player: GridPos,
    val gems: Set<GridPos>,
    val crates: Set<GridPos>,
    val crackedRemaining: Set<GridPos>,
    val switchOn: Boolean
)

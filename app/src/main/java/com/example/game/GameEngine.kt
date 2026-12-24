package com.example.game

import com.example.audio.SfxType
import java.util.ArrayDeque
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure Kotlin puzzle-action engine handling dash physics, mirror deflections, teleporters,
 * cracked blocks, switches/gates, crate pushing, live patrolling bugs, pulsing spikes,
 * combo timers, particles, shockwaves, floating score popups, and a BFS LevelSolver.
 */
class GameEngine(
    level: LevelDef,
    private val onSfx: (SfxType, Int) -> Unit = { _, _ -> }
) {
    private var level: LevelDef = level
    private var tiles: MutableList<TileType> = mutableListOf()
    private var gems: MutableSet<GridPos> = mutableSetOf()
    private var totalGems: Int = 0
    private var crates: MutableSet<GridPos> = mutableSetOf()
    private var plates: MutableSet<GridPos> = mutableSetOf()
    private var switchOn: Boolean = false
    private var portalPos: GridPos = GridPos(1, 1)
    private var teleportA: GridPos? = null
    private var teleportB: GridPos? = null

    private var playerGrid: GridPos = GridPos(1, 1)
    private var visualX: Float = 1f
    private var visualY: Float = 1f
    private var facing: Direction = Direction.RIGHT

    private var isDashing: Boolean = false
    private var dashDir: Direction = Direction.RIGHT
    private var dashTarget: GridPos = GridPos(1, 1)
    private var dashQueueSegments: ArrayDeque<DashSegment> = ArrayDeque()
    private var pendingEndAction: PendingEndAction? = null

    private var squashX: Float = 1f
    private var squashY: Float = 1f
    private var shakeIntensity: Float = 0f

    private var moves: Int = 0
    private var score: Int = 0
    private var combo: Int = 0
    private var comboTimer: Float = 0f
    private var elapsedMs: Long = 0L
    private var tickTimeSec: Float = 0f
    private var phase: GamePhase = GamePhase.PLAYING
    private var starsEarned: Int = 0
    private var portalWasUnlocked: Boolean = false
    private var hintDir: Direction? = null
    private var hintUsed: Boolean = false

    private var trail: MutableList<DashTrailPoint> = mutableListOf()
    private var particles: MutableList<Particle> = mutableListOf()
    private var popups: MutableList<FloatingPopup> = mutableListOf()
    private var shockwaves: MutableList<Shockwave> = mutableListOf()
    private var activeBugs: List<ActiveBug> = emptyList()
    private val rand = Random(42)

    private val dashSpeedTilesPerSec = 17.5f

    private data class DashSegment(
        val to: GridPos,
        val dir: Direction,
        val teleportTo: GridPos? = null,
        val hitMirror: Boolean = false,
        val hitSwitch: Boolean = false
    )

    private sealed interface PendingEndAction {
        data class Crack(val pos: GridPos) : PendingEndAction
        data class PushCrate(val from: GridPos, val to: GridPos) : PendingEndAction
    }

    init {
        loadLevel(level)
    }

    fun loadLevel(newLevel: LevelDef) {
        level = newLevel
        tiles = MutableList(newLevel.width * newLevel.height) { TileType.FLOOR }
        gems.clear()
        crates.clear()
        plates.clear()
        teleportA = null
        teleportB = null
        switchOn = false
        moves = 0
        score = 0
        combo = 0
        comboTimer = 0f
        elapsedMs = 0L
        tickTimeSec = 0f
        phase = GamePhase.PLAYING
        starsEarned = 0
        hintDir = null
        hintUsed = false
        isDashing = false
        dashQueueSegments.clear()
        pendingEndAction = null
        squashX = 1f
        squashY = 1f
        shakeIntensity = 0f
        trail.clear()
        particles.clear()
        popups.clear()
        shockwaves.clear()

        for (y in 0 until newLevel.height) {
            val row = newLevel.gridLines[y]
            for (x in 0 until newLevel.width) {
                val pos = GridPos(x, y)
                val ch = row[x]
                val tile = when (ch) {
                    '#' -> TileType.WALL
                    'C' -> TileType.CRACK_BLOCK
                    'K' -> TileType.SWITCH
                    'X' -> TileType.GATE_CORAL
                    'O' -> TileType.GATE_MINT
                    '/' -> TileType.MIRROR_SLASH
                    '\\' -> TileType.MIRROR_BACKSLASH
                    'T' -> {
                        teleportA = pos
                        TileType.TELEPORT_A
                    }
                    'U' -> {
                        teleportB = pos
                        TileType.TELEPORT_B
                    }
                    'L' -> {
                        plates.add(pos)
                        TileType.PLATE
                    }
                    '!' -> TileType.SPIKE_PULSE
                    'P' -> {
                        portalPos = pos
                        TileType.PORTAL
                    }
                    'S' -> {
                        playerGrid = pos
                        TileType.FLOOR
                    }
                    'G' -> {
                        gems.add(pos)
                        TileType.FLOOR
                    }
                    'B' -> {
                        crates.add(pos)
                        TileType.FLOOR
                    }
                    else -> TileType.FLOOR
                }
                tiles[y * newLevel.width + x] = tile
            }
        }
        totalGems = gems.size
        visualX = playerGrid.x.toFloat()
        visualY = playerGrid.y.toFloat()
        portalWasUnlocked = isPortalUnlocked()
        updateBugs(0f)
    }

    fun restart() {
        loadLevel(level)
    }

    fun requestHint(): Direction? {
        if (phase != GamePhase.PLAYING || isDashing) return null
        val dir = LevelSolver.findNextBestMove(
            level = level,
            startState = SolverState(
                player = playerGrid,
                gems = gems.toSet(),
                crates = crates.toSet(),
                crackedRemaining = collectCracked(),
                switchOn = switchOn
            )
        )
        hintDir = dir
        if (dir != null) {
            hintUsed = true
            onSfx(SfxType.POP, 2)
        }
        return dir
    }

    fun requestDash(direction: Direction): Boolean {
        if (phase != GamePhase.PLAYING || isDashing) return false

        val plan = computeDashPlan(playerGrid, direction)
        if (plan.segments.isEmpty() && plan.endAction == null) {
            // Subtle bump against adjacent wall
            facing = direction
            squashX = if (direction.dx != 0) 0.72f else 1.18f
            squashY = if (direction.dy != 0) 0.72f else 1.18f
            shakeIntensity = 0.25f
            onSfx(SfxType.WALL_BUMP, 1)
            return false
        }

        hintDir = null
        facing = direction
        moves += 1
        isDashing = true
        dashQueueSegments.clear()
        plan.segments.forEach { dashQueueSegments.addLast(it) }
        pendingEndAction = plan.endAction

        if (dashQueueSegments.isNotEmpty()) {
            val first = dashQueueSegments.removeFirst()
            dashDir = first.dir
            dashTarget = first.to
            onSfx(SfxType.DASH, 1)
            spawnShockwave(visualX + 0.5f, visualY + 0.5f, 0.9f, 0xFF4CC9F0L)
        } else {
            finishDash()
        }
        return true
    }

    fun step(dtSeconds: Float) {
        val dt = dtSeconds.coerceIn(0f, 0.05f)
        tickTimeSec += dt

        if (phase == GamePhase.PLAYING) {
            elapsedMs += (dt * 1000f).toLong()
            updateBugs(tickTimeSec)

            if (comboTimer > 0f) {
                comboTimer = (comboTimer - dt).coerceAtLeast(0f)
                if (comboTimer == 0f) combo = 0
            }

            if (isDashing) {
                stepDash(dt)
            } else {
                // Smoothly relax squash & stretch
                squashX += (1f - squashX) * (dt * 14f).coerceAtMost(1f)
                squashY += (1f - squashY) * (dt * 14f).coerceAtMost(1f)
            }

            checkHazards()
            checkPortalWin()
        }

        // Decay screen shake & FX always so victory confetti dances!
        shakeIntensity = (shakeIntensity - dt * 2.4f).coerceAtLeast(0f)

        trail.replaceAll { it.copy(life = it.life - dt * 3.6f) }
        trail.removeAll { it.life <= 0f }

        particles.replaceAll { p ->
            p.copy(
                x = p.x + p.vx * dt,
                y = p.y + p.vy * dt,
                vy = p.vy + (if (p.isStar) 2.2f else 3.8f) * dt,
                life = p.life - dt
            )
        }
        particles.removeAll { it.life <= 0f }

        popups.replaceAll { pop ->
            pop.copy(
                y = pop.y - 0.95f * dt,
                life = pop.life - dt
            )
        }
        popups.removeAll { it.life <= 0f }

        shockwaves.replaceAll { sw ->
            val nextRadius = sw.radius + (sw.maxRadius - sw.radius) * (dt * 9f).coerceAtMost(1f)
            sw.copy(radius = nextRadius, life = sw.life - dt * 2.8f)
        }
        shockwaves.removeAll { it.life <= 0f }
    }

    private fun stepDash(dt: Float) {
        val dx = dashTarget.x - visualX
        val dy = dashTarget.y - visualY
        val dist = sqrt(dx * dx + dy * dy)
        val move = dashSpeedTilesPerSec * dt

        squashX = if (dashDir.dx != 0) 1.32f else 0.78f
        squashY = if (dashDir.dy != 0) 1.32f else 0.78f
        trail.add(DashTrailPoint(visualX + 0.5f, visualY + 0.5f, 1f))

        val prevCell = GridPos(Math.round(visualX), Math.round(visualY))

        if (dist <= move) {
            visualX = dashTarget.x.toFloat()
            visualY = dashTarget.y.toFloat()
            playerGrid = dashTarget
            handleCellEnter(playerGrid)

            val tileHere = tileAt(playerGrid.x, playerGrid.y)
            if (tileHere == TileType.SWITCH) {
                switchOn = !switchOn
                onSfx(SfxType.SWITCH, 1)
                spawnBurst(playerGrid.x + 0.5f, playerGrid.y + 0.5f, 0xFFFF5E7EL, 10)
                spawnPopup("SWITCH!", playerGrid.x + 0.5f, playerGrid.y + 0.1f, 0xFFFF5E7EL)
            } else if (tileHere == TileType.MIRROR_SLASH || tileHere == TileType.MIRROR_BACKSLASH) {
                onSfx(SfxType.RICOCHET, 1)
                spawnShockwave(playerGrid.x + 0.5f, playerGrid.y + 0.5f, 1.0f, 0xFF2CE5C2L)
            }

            // Handle teleport warp
            val nextSeg = dashQueueSegments.firstOrNull()
            if (tileHere == TileType.TELEPORT_A && teleportB != null && nextSeg?.teleportTo == teleportB) {
                onSfx(SfxType.TELEPORT, 1)
                spawnBurst(playerGrid.x + 0.5f, playerGrid.y + 0.5f, 0xFFA855F7L, 12)
                playerGrid = teleportB!!
                visualX = playerGrid.x.toFloat()
                visualY = playerGrid.y.toFloat()
                spawnBurst(playerGrid.x + 0.5f, playerGrid.y + 0.5f, 0xFFA855F7L, 12)
                handleCellEnter(playerGrid)
            } else if (tileHere == TileType.TELEPORT_B && teleportA != null && nextSeg?.teleportTo == teleportA) {
                onSfx(SfxType.TELEPORT, 1)
                spawnBurst(playerGrid.x + 0.5f, playerGrid.y + 0.5f, 0xFFA855F7L, 12)
                playerGrid = teleportA!!
                visualX = playerGrid.x.toFloat()
                visualY = playerGrid.y.toFloat()
                spawnBurst(playerGrid.x + 0.5f, playerGrid.y + 0.5f, 0xFFA855F7L, 12)
                handleCellEnter(playerGrid)
            }

            if (checkHazards()) return
            if (checkPortalWin()) return

            if (dashQueueSegments.isNotEmpty()) {
                val seg = dashQueueSegments.removeFirst()
                dashDir = seg.dir
                facing = seg.dir
                dashTarget = seg.to
            } else {
                finishDash()
            }
        } else {
            visualX += (dx / dist) * move
            visualY += (dy / dist) * move
            val curCell = GridPos(Math.round(visualX), Math.round(visualY))
            if (curCell != prevCell) {
                playerGrid = curCell
                handleCellEnter(curCell)
                if (checkHazards()) return
                if (checkPortalWin()) return
            }
        }
    }

    private fun finishDash() {
        isDashing = false
        val end = pendingEndAction
        pendingEndAction = null

        when (end) {
            is PendingEndAction.Crack -> {
                setTile(end.pos.x, end.pos.y, TileType.FLOOR)
                score += 50
                onSfx(SfxType.CRACK, 1)
                shakeIntensity = 0.45f
                spawnBurst(end.pos.x + 0.5f, end.pos.y + 0.5f, 0xFFFFB74DL, 14)
                spawnPopup("+50", end.pos.x + 0.5f, end.pos.y + 0.1f, 0xFFFFC93CL)
            }
            is PendingEndAction.PushCrate -> {
                if (crates.remove(end.from)) {
                    crates.add(end.to)
                    score += 40
                    onSfx(SfxType.CRATE_PUSH, 1)
                    shakeIntensity = 0.35f
                    spawnBurst(end.to.x + 0.5f, end.to.y + 0.5f, 0xFFFFC93CL, 10)
                    if (plates.contains(end.to)) {
                        spawnPopup("CLICK!", end.to.x + 0.5f, end.to.y + 0.05f, 0xFF2CE5C2L)
                        spawnShockwave(end.to.x + 0.5f, end.to.y + 0.5f, 1.3f, 0xFF2CE5C2L)
                    }
                    checkPortalUnlockFeedback()
                }
            }
            null -> {
                onSfx(SfxType.WALL_BUMP, 1)
                shakeIntensity = 0.2f
            }
        }

        squashX = if (dashDir.dx != 0) 0.72f else 1.24f
        squashY = if (dashDir.dy != 0) 0.72f else 1.24f
        checkPortalWin()
    }

    private fun handleCellEnter(pos: GridPos) {
        if (gems.remove(pos)) {
            combo = (combo + 1).coerceAtMost(8)
            comboTimer = 2.6f
            val pts = 100 * combo
            score += pts
            onSfx(SfxType.GEM, combo)
            spawnBurst(pos.x + 0.5f, pos.y + 0.5f, 0xFFFFC93CL, 14, stars = true)
            val label = if (combo > 1) "+$pts x$combo!" else "+$pts"
            spawnPopup(label, pos.x + 0.5f, pos.y + 0.1f, if (combo > 1) 0xFF2CE5C2L else 0xFFFFC93CL)
            checkPortalUnlockFeedback()
        }
    }

    private fun checkPortalUnlockFeedback() {
        val unlocked = isPortalUnlocked()
        if (unlocked && !portalWasUnlocked) {
            portalWasUnlocked = true
            onSfx(SfxType.PORTAL_OPEN, 1)
            spawnShockwave(portalPos.x + 0.5f, portalPos.y + 0.5f, 1.9f, 0xFFFFC93CL)
            spawnBurst(portalPos.x + 0.5f, portalPos.y + 0.5f, 0xFF2CE5C2L, 18, stars = true)
            spawnPopup("OPEN!", portalPos.x + 0.5f, portalPos.y - 0.1f, 0xFFFFC93CL)
        }
    }

    private fun checkHazards(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        val px = visualX + 0.5f
        val py = visualY + 0.5f

        // Check pulsing spikes
        if (currentSpikeState() >= 0.66f) {
            val cellX = Math.round(visualX)
            val cellY = Math.round(visualY)
            if (tileAt(cellX, cellY) == TileType.SPIKE_PULSE) {
                triggerLoss()
                return true
            }
        }

        // Check live patrol bugs
        for (bug in activeBugs) {
            val dx = px - (bug.x + 0.5f)
            val dy = py - (bug.y + 0.5f)
            if (dx * dx + dy * dy < 0.34f * 0.34f) {
                triggerLoss()
                return true
            }
        }
        return false
    }

    private fun triggerLoss() {
        phase = GamePhase.LOST
        isDashing = false
        shakeIntensity = 0.85f
        onSfx(SfxType.HURT, 1)
        spawnBurst(visualX + 0.5f, visualY + 0.5f, 0xFFFF5E7EL, 22, stars = true)
    }

    private fun checkPortalWin(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        if (isPortalUnlocked() && playerGrid == portalPos) {
            phase = GamePhase.WON
            isDashing = false
            val parBonus = ((level.parMoves - moves).coerceAtLeast(0)) * 120
            val speedBonus = ((level.threeStarSeconds - (elapsedMs / 1000L).toInt()).coerceAtLeast(0)) * 25
            val totalFinal = score + 500 + parBonus + speedBonus
            score = totalFinal.coerceAtMost(100000)
            starsEarned = when {
                moves <= level.parMoves + 1 && !hintUsed -> 3
                moves <= level.parMoves + 4 -> 2
                else -> 1
            }
            onSfx(SfxType.VICTORY, 1)
            repeat(3) { idx ->
                val color = when (idx) {
                    0 -> 0xFFFFC93CL
                    1 -> 0xFF2CE5C2L
                    else -> 0xFFFF5E7EL
                }
                spawnBurst(portalPos.x + 0.5f, portalPos.y + 0.5f, color, 18, stars = true)
            }
            return true
        }
        return false
    }

    private fun isPortalUnlocked(): Boolean {
        val allGems = gems.isEmpty()
        val allPlates = plates.isEmpty() || plates.all { crates.contains(it) }
        return allGems && allPlates
    }

    private fun updateBugs(timeSec: Float) {
        activeBugs = level.bugs.map { def ->
            if (def.waypoints.size < 2) {
                ActiveBug(def, def.waypoints[0].x.toFloat(), def.waypoints[0].y.toFloat(), 1f, 0f)
            } else {
                val segLengths = FloatArray(def.waypoints.size - 1) { i ->
                    val a = def.waypoints[i]
                    val b = def.waypoints[i + 1]
                    sqrt(((b.x - a.x) * (b.x - a.x) + (b.y - a.y) * (b.y - a.y)).toFloat())
                }
                val oneWay = segLengths.sum().coerceAtLeast(0.01f)
                val totalLoop = oneWay * 2f
                val traveled = ((timeSec * def.tilesPerSecond) + def.startPhase * totalLoop) % totalLoop
                val forward = traveled <= oneWay
                val distAlong = if (forward) traveled else totalLoop - traveled
                var rem = distAlong
                var bx = def.waypoints[0].x.toFloat()
                var by = def.waypoints[0].y.toFloat()
                var fx = 1f
                for (i in segLengths.indices) {
                    if (rem <= segLengths[i] || i == segLengths.lastIndex) {
                        val t = (rem / segLengths[i].coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                        val a = def.waypoints[i]
                        val b = def.waypoints[i + 1]
                        bx = a.x + (b.x - a.x) * t
                        by = a.y + (b.y - a.y) * t
                        val dirX = if (forward) (b.x - a.x) else (a.x - b.x)
                        fx = if (dirX >= 0) 1f else -1f
                        break
                    }
                    rem -= segLengths[i]
                }
                ActiveBug(def, bx, by, fx, traveled / totalLoop)
            }
        }
    }

    private fun currentSpikeState(): Float =
        (tickTimeSec % level.spikePeriodSec) / level.spikePeriodSec

    private fun tileAt(x: Int, y: Int): TileType {
        if (x < 0 || y < 0 || x >= level.width || y >= level.height) return TileType.WALL
        return tiles[y * level.width + x]
    }

    private fun setTile(x: Int, y: Int, type: TileType) {
        if (x < 0 || y < 0 || x >= level.width || y >= level.height) return
        tiles[y * level.width + x] = type
    }

    private fun collectCracked(): Set<GridPos> {
        val out = mutableSetOf<GridPos>()
        for (y in 0 until level.height) {
            for (x in 0 until level.width) {
                if (tileAt(x, y) == TileType.CRACK_BLOCK) out.add(GridPos(x, y))
            }
        }
        return out
    }

    private data class DashPlan(
        val segments: List<DashSegment>,
        val endAction: PendingEndAction?
    )

    private fun computeDashPlan(start: GridPos, initialDir: Direction): DashPlan {
        val segments = mutableListOf<DashSegment>()
        var cur = start
        var dir = initialDir
        var simSwitch = switchOn
        var segStart = start
        var stepsGuard = 0
        var endAction: PendingEndAction? = null
        val visitedTurns = mutableSetOf<Triple<Int, Int, Direction>>()

        while (stepsGuard < 40) {
            stepsGuard++
            val nx = cur.x + dir.dx
            val ny = cur.y + dir.dy
            val next = GridPos(nx, ny)
            val nextTile = tileAt(nx, ny)

            val isSolidGate = (nextTile == TileType.GATE_CORAL && !simSwitch) ||
                (nextTile == TileType.GATE_MINT && simSwitch)

            if (nextTile == TileType.WALL || isSolidGate) {
                if (cur != segStart) segments.add(DashSegment(cur, dir))
                break
            }

            if (nextTile == TileType.CRACK_BLOCK) {
                if (cur != segStart) segments.add(DashSegment(cur, dir))
                endAction = PendingEndAction.Crack(next)
                break
            }

            if (crates.contains(next)) {
                if (cur != segStart) segments.add(DashSegment(cur, dir))
                val pushX = next.x + dir.dx
                val pushY = next.y + dir.dy
                val pushPos = GridPos(pushX, pushY)
                val pushTile = tileAt(pushX, pushY)
                val pushBlocked = pushTile == TileType.WALL ||
                    pushTile == TileType.CRACK_BLOCK ||
                    (pushTile == TileType.GATE_CORAL && !simSwitch) ||
                    (pushTile == TileType.GATE_MINT && simSwitch) ||
                    crates.contains(pushPos)
                if (!pushBlocked) {
                    endAction = PendingEndAction.PushCrate(next, pushPos)
                }
                break
            }

            cur = next

            // Stop right on the unlocked portal!
            val portalReady = gems.isEmpty() && (plates.isEmpty() || plates.all { crates.contains(it) })
            if (nextTile == TileType.PORTAL && portalReady) {
                segments.add(DashSegment(cur, dir))
                break
            }

            if (nextTile == TileType.SWITCH) {
                simSwitch = !simSwitch
                segments.add(DashSegment(cur, dir, hitSwitch = true))
                segStart = cur
            } else if (nextTile == TileType.MIRROR_SLASH || nextTile == TileType.MIRROR_BACKSLASH) {
                val reflected = reflect(dir, nextTile)
                val key = Triple(cur.x, cur.y, reflected)
                segments.add(DashSegment(cur, dir, hitMirror = true))
                segStart = cur
                if (!visitedTurns.add(key)) break
                dir = reflected
            } else if (nextTile == TileType.TELEPORT_A && teleportB != null) {
                segments.add(DashSegment(cur, dir, teleportTo = teleportB))
                cur = teleportB!!
                segStart = cur
            } else if (nextTile == TileType.TELEPORT_B && teleportA != null) {
                segments.add(DashSegment(cur, dir, teleportTo = teleportA))
                cur = teleportA!!
                segStart = cur
            }
        }

        return DashPlan(segments, endAction)
    }

    private fun spawnBurst(x: Float, y: Float, colorArgb: Long, count: Int, stars: Boolean = false) {
        repeat(count) {
            val angle = rand.nextDouble() * PI * 2.0
            val speed = 1.6f + rand.nextFloat() * 3.8f
            val life = 0.35f + rand.nextFloat() * 0.45f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat() - 1.2f,
                    radius = 0.06f + rand.nextFloat() * 0.08f,
                    colorArgb = colorArgb,
                    life = life,
                    maxLife = life,
                    isStar = stars && it % 2 == 0
                )
            )
        }
    }

    private fun spawnPopup(text: String, x: Float, y: Float, colorArgb: Long) {
        popups.add(FloatingPopup(text, x, y, colorArgb, 0.85f, 0.85f))
    }

    private fun spawnShockwave(x: Float, y: Float, maxRadius: Float, colorArgb: Long) {
        shockwaves.add(Shockwave(x, y, 0.12f, maxRadius, colorArgb, 0.4f))
    }

    fun snapshot(): GameSnapshot = GameSnapshot(
        level = level,
        tiles = tiles.toList(),
        gems = gems.toSet(),
        totalGems = totalGems,
        crates = crates.toSet(),
        plates = plates.toSet(),
        switchOn = switchOn,
        portalPos = portalPos,
        playerGrid = playerGrid,
        playerVisualX = visualX,
        playerVisualY = visualY,
        playerFacing = facing,
        isDashing = isDashing,
        squashX = squashX,
        squashY = squashY,
        bugs = activeBugs,
        spikeState = currentSpikeState(),
        moves = moves,
        score = score,
        combo = combo,
        comboTimer = comboTimer,
        elapsedMs = elapsedMs,
        phase = phase,
        starsEarned = starsEarned,
        portalUnlocked = isPortalUnlocked(),
        hintDirection = hintDir,
        hintUsed = hintUsed,
        shakeIntensity = shakeIntensity,
        trail = trail.toList(),
        particles = particles.toList(),
        popups = popups.toList(),
        shockwaves = shockwaves.toList(),
        tickTimeSec = tickTimeSec
    )

    companion object {
        fun reflect(dir: Direction, mirror: TileType): Direction = when (mirror) {
            TileType.MIRROR_SLASH -> when (dir) {
                Direction.RIGHT -> Direction.UP
                Direction.UP -> Direction.RIGHT
                Direction.LEFT -> Direction.DOWN
                Direction.DOWN -> Direction.LEFT
            }
            TileType.MIRROR_BACKSLASH -> when (dir) {
                Direction.RIGHT -> Direction.DOWN
                Direction.DOWN -> Direction.RIGHT
                Direction.LEFT -> Direction.UP
                Direction.UP -> Direction.LEFT
            }
            else -> dir
        }
    }
}

/**
 * Deterministic BFS solver used both in unit tests (verifying every handcrafted level
 * is 100% solvable) and for the in-game lightbulb Hint button!
 */
object LevelSolver {
    fun solve(level: LevelDef, maxStates: Int = 25000): List<Direction>? {
        val parsed = parseLevel(level)
        return bfs(parsed.baseTiles, parsed.width, parsed.height, parsed.plates, parsed.portal, parsed.tpA, parsed.tpB, parsed.initial, maxStates)
    }

    fun findNextBestMove(level: LevelDef, startState: SolverState, maxStates: Int = 18000): Direction? {
        val parsed = parseLevel(level)
        return bfs(parsed.baseTiles, parsed.width, parsed.height, parsed.plates, parsed.portal, parsed.tpA, parsed.tpB, startState, maxStates)?.firstOrNull()
    }

    private data class ParsedLevel(
        val baseTiles: List<TileType>,
        val width: Int,
        val height: Int,
        val plates: Set<GridPos>,
        val portal: GridPos,
        val tpA: GridPos?,
        val tpB: GridPos?,
        val initial: SolverState
    )

    private fun parseLevel(level: LevelDef): ParsedLevel {
        val tiles = MutableList(level.width * level.height) { TileType.FLOOR }
        val gems = mutableSetOf<GridPos>()
        val crates = mutableSetOf<GridPos>()
        val cracked = mutableSetOf<GridPos>()
        val plates = mutableSetOf<GridPos>()
        var start = GridPos(1, 1)
        var portal = GridPos(1, 1)
        var tpA: GridPos? = null
        var tpB: GridPos? = null

        for (y in 0 until level.height) {
            val row = level.gridLines[y]
            for (x in 0 until level.width) {
                val p = GridPos(x, y)
                val t = when (row[x]) {
                    '#' -> TileType.WALL
                    'C' -> {
                        cracked.add(p)
                        TileType.FLOOR
                    }
                    'K' -> TileType.SWITCH
                    'X' -> TileType.GATE_CORAL
                    'O' -> TileType.GATE_MINT
                    '/' -> TileType.MIRROR_SLASH
                    '\\' -> TileType.MIRROR_BACKSLASH
                    'T' -> { tpA = p; TileType.TELEPORT_A }
                    'U' -> { tpB = p; TileType.TELEPORT_B }
                    'L' -> { plates.add(p); TileType.PLATE }
                    '!' -> TileType.SPIKE_PULSE
                    'P' -> { portal = p; TileType.PORTAL }
                    'S' -> { start = p; TileType.FLOOR }
                    'G' -> { gems.add(p); TileType.FLOOR }
                    'B' -> { crates.add(p); TileType.FLOOR }
                    else -> TileType.FLOOR
                }
                tiles[y * level.width + x] = t
            }
        }
        return ParsedLevel(
            baseTiles = tiles,
            width = level.width,
            height = level.height,
            plates = plates,
            portal = portal,
            tpA = tpA,
            tpB = tpB,
            initial = SolverState(start, gems, crates, cracked, false)
        )
    }

    private fun bfs(
        baseTiles: List<TileType>,
        width: Int,
        height: Int,
        plates: Set<GridPos>,
        portal: GridPos,
        tpA: GridPos?,
        tpB: GridPos?,
        start: SolverState,
        maxStates: Int
    ): List<Direction>? {
        val queue = ArrayDeque<Pair<SolverState, List<Direction>>>()
        val visited = HashSet<SolverState>()
        queue.add(start to emptyList())
        visited.add(start)

        while (queue.isNotEmpty() && visited.size < maxStates) {
            val (state, path) = queue.removeFirst()
            if (state.gems.isEmpty() && (plates.isEmpty() || plates.all { state.crates.contains(it) }) && state.player == portal) {
                return path
            }

            for (dir in Direction.entries) {
                val next = simulateDash(baseTiles, width, height, plates, portal, tpA, tpB, state, dir)
                if (next != state && visited.add(next)) {
                    val nextPath = path + dir
                    if (next.gems.isEmpty() && (plates.isEmpty() || plates.all { next.crates.contains(it) }) && next.player == portal) {
                        return nextPath
                    }
                    queue.add(next to nextPath)
                }
            }
        }
        return null
    }

    private fun simulateDash(
        baseTiles: List<TileType>,
        width: Int,
        height: Int,
        plates: Set<GridPos>,
        portal: GridPos,
        tpA: GridPos?,
        tpB: GridPos?,
        state: SolverState,
        initialDir: Direction
    ): SolverState {
        fun tileAt(x: Int, y: Int): TileType =
            if (x < 0 || y < 0 || x >= width || y >= height) TileType.WALL else baseTiles[y * width + x]

        var cur = state.player
        var dir = initialDir
        val gems = state.gems.toMutableSet()
        val crates = state.crates.toMutableSet()
        val cracked = state.crackedRemaining.toMutableSet()
        var sw = state.switchOn
        val visitedTurns = mutableSetOf<Triple<Int, Int, Direction>>()
        var guard = 0

        while (guard < 40) {
            guard++
            val nx = cur.x + dir.dx
            val ny = cur.y + dir.dy
            val next = GridPos(nx, ny)
            val t = tileAt(nx, ny)
            val gateClosed = (t == TileType.GATE_CORAL && !sw) || (t == TileType.GATE_MINT && sw)
            if (t == TileType.WALL || gateClosed) break
            if (cracked.contains(next)) {
                cracked.remove(next)
                break
            }
            if (crates.contains(next)) {
                val px = next.x + dir.dx
                val py = next.y + dir.dy
                val pPos = GridPos(px, py)
                val pt = tileAt(px, py)
                val pBlocked = pt == TileType.WALL ||
                    cracked.contains(pPos) ||
                    (pt == TileType.GATE_CORAL && !sw) ||
                    (pt == TileType.GATE_MINT && sw) ||
                    crates.contains(pPos)
                if (!pBlocked) {
                    crates.remove(next)
                    crates.add(pPos)
                }
                break
            }

            cur = next
            gems.remove(cur)

            if (cur == portal && gems.isEmpty() && (plates.isEmpty() || plates.all { crates.contains(it) })) {
                break
            }

            if (t == TileType.SWITCH) {
                sw = !sw
            } else if (t == TileType.MIRROR_SLASH || t == TileType.MIRROR_BACKSLASH) {
                dir = GameEngine.reflect(dir, t)
                if (!visitedTurns.add(Triple(cur.x, cur.y, dir))) break
            } else if (t == TileType.TELEPORT_A && tpB != null) {
                cur = tpB
                gems.remove(cur)
            } else if (t == TileType.TELEPORT_B && tpA != null) {
                cur = tpA
                gems.remove(cur)
            }
        }

        return SolverState(cur, gems, crates, cracked, sw)
    }
}

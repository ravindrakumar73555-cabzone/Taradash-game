package com.example.game

/**
 * 15 handcrafted, progressively challenging puzzle-action levels across 3 vibrant worlds.
 * Every level is verified solvable by LevelSolver in ExampleUnitTest.
 *
 * Legend:
 *  # = Wall              . = Floor             S = Start
 *  G = Star Gem          P = Golden Portal     C = Smashable Crack Block
 *  K = Switch            X = Coral Gate        O = Mint Gate
 *  / = Mirror (/)        \ = Mirror (\)        T/U = Teleport Pair
 *  B = Sun Crate         L = Pressure Plate    ! = Pulsing Spike
 */
object LevelCatalog {

    val levels: List<LevelDef> = listOf(
        // ─────────────────────────────────────────────
        // WORLD 1: SUNNY MEADOW (Friendly & Joyful)
        // ─────────────────────────────────────────────
        LevelDef(
            number = 1,
            world = WorldId.SUNNY_MEADOW,
            title = "First Dash",
            tip = "Swipe or tap arrows to dash and grab every star gem!",
            gridLines = listOf(
                "#######",
                "#S...G#",
                "#..#..#",
                "#G...P#",
                "#######"
            ),
            parMoves = 4,
            threeStarSeconds = 18,
            difficulty = 1
        ),
        LevelDef(
            number = 2,
            world = WorldId.SUNNY_MEADOW,
            title = "Zigzag Garden",
            tip = "Stop on blocks to bounce around corners!",
            gridLines = listOf(
                "#######",
                "#S..G.#",
                "###.#.#",
                "#G..#P#",
                "#.#...#",
                "#..G..#",
                "#######"
            ),
            parMoves = 8,
            threeStarSeconds = 26,
            difficulty = 1
        ),
        LevelDef(
            number = 3,
            world = WorldId.SUNNY_MEADOW,
            title = "Smash & Spark",
            tip = "Dash right into cracked blocks to smash them open!",
            gridLines = listOf(
                "#######",
                "#S.C.G#",
                "#.#.#.#",
                "#G.C.P#",
                "#.#.#.#",
                "#..G..#",
                "#######"
            ),
            parMoves = 5,
            threeStarSeconds = 26,
            difficulty = 2
        ),
        LevelDef(
            number = 4,
            world = WorldId.SUNNY_MEADOW,
            title = "Gate Switch",
            tip = "Hit the glowing diamond switch to open coral gates!",
            gridLines = listOf(
                "#######",
                "#S.G.K#",
                "#.#.#.#",
                "#G..#.#",
                "#.#.#X#",
                "#G..#P#",
                "#######"
            ),
            parMoves = 5,
            threeStarSeconds = 30,
            difficulty = 2
        ),
        LevelDef(
            number = 5,
            world = WorldId.SUNNY_MEADOW,
            title = "Meadow Vault",
            tip = "Toggle coral and mint gates to reach the portal!",
            gridLines = listOf(
                "#######",
                "#S.K.G#",
                "#.#.#X#",
                "#G.C.O#",
                "#.#.#.#",
                "#G...P#",
                "#######"
            ),
            parMoves = 5,
            threeStarSeconds = 28,
            difficulty = 2
        ),

        // ─────────────────────────────────────────────
        // WORLD 2: CORAL LAGOON (Mirrors, Portals & Bugs)
        // ─────────────────────────────────────────────
        LevelDef(
            number = 6,
            world = WorldId.CORAL_LAGOON,
            title = "Prism Bounce",
            tip = "Mirror prisms ricochet your dash in mid-flight!",
            gridLines = listOf(
                "#######",
                "#S.G.\\#",
                "#.###.#",
                "#/.G.G#",
                "#.#.#.#",
                "#\\...P#",
                "#######"
            ),
            parMoves = 4,
            threeStarSeconds = 24,
            difficulty = 2
        ),
        LevelDef(
            number = 7,
            world = WorldId.CORAL_LAGOON,
            title = "Twin Pearls",
            tip = "Zip through glowing teleport rings without losing speed!",
            gridLines = listOf(
                "#######",
                "#S.G.T#",
                "#######",
                "#U.G..#",
                "#.#.#.#",
                "#G...P#",
                "#######"
            ),
            parMoves = 5,
            threeStarSeconds = 28,
            difficulty = 3
        ),
        LevelDef(
            number = 8,
            world = WorldId.CORAL_LAGOON,
            title = "Crab Patrol",
            tip = "Time your dash past the patrolling shell bug!",
            gridLines = listOf(
                "#######",
                "#S...G#",
                "#.#.#.#",
                "#..G..#",
                "###.#.#",
                "#G...P#",
                "#######"
            ),
            parMoves = 6,
            threeStarSeconds = 28,
            difficulty = 3,
            bugs = listOf(
                PatrolBugDef(
                    waypoints = listOf(GridPos(1, 3), GridPos(5, 3)),
                    tilesPerSecond = 1.9f
                )
            )
        ),
        LevelDef(
            number = 9,
            world = WorldId.CORAL_LAGOON,
            title = "Laser Reef",
            tip = "Combine mirrors and teleports to scoop every gem!",
            gridLines = listOf(
                "#######",
                "#S.G.T#",
                "#.#.###",
                "#U.G.\\#",
                "###.#.#",
                "#G../P#",
                "#######"
            ),
            parMoves = 5,
            threeStarSeconds = 30,
            difficulty = 3,
            bugs = listOf(
                PatrolBugDef(
                    waypoints = listOf(GridPos(1, 5), GridPos(4, 5)),
                    tilesPerSecond = 2.0f,
                    startPhase = 0.3f
                )
            )
        ),
        LevelDef(
            number = 10,
            world = WorldId.CORAL_LAGOON,
            title = "Lagoon Twist",
            tip = "Flip the switch, smash the crack, dodge the bug!",
            gridLines = listOf(
                "#######",
                "#S.C.K#",
                "#.#.#X#",
                "#G.G..#",
                "#.#.#.#",
                "#G...P#",
                "#######"
            ),
            parMoves = 7,
            threeStarSeconds = 36,
            difficulty = 4,
            bugs = listOf(
                PatrolBugDef(
                    waypoints = listOf(GridPos(1, 3), GridPos(5, 3)),
                    tilesPerSecond = 2.25f
                )
            )
        ),

        // ─────────────────────────────────────────────
        // WORLD 3: STARLIGHT CITADEL (Crates, Spikes & Speed)
        // ─────────────────────────────────────────────
        LevelDef(
            number = 11,
            world = WorldId.STARLIGHT_CITADEL,
            title = "Sun Crate",
            tip = "Push the sun crate onto the star plate to unlock the portal!",
            gridLines = listOf(
                "#######",
                "#S.B.L#",
                "#..#..#",
                "#G...G#",
                "#.#.#.#",
                "#..P..#",
                "#######"
            ),
            parMoves = 8,
            threeStarSeconds = 35,
            difficulty = 3
        ),
        LevelDef(
            number = 12,
            world = WorldId.STARLIGHT_CITADEL,
            title = "Spike Rhythm",
            tip = "Dash when pulsing spikes dim to dark indigo!",
            gridLines = listOf(
                "#######",
                "#S!G!K#",
                "#.#.#.#",
                "#G.X.G#",
                "#.#.#.#",
                "#!.P.!#",
                "#######"
            ),
            parMoves = 6,
            threeStarSeconds = 32,
            difficulty = 4,
            spikePeriodSec = 2.6f
        ),
        LevelDef(
            number = 13,
            world = WorldId.STARLIGHT_CITADEL,
            title = "Twin Guard",
            tip = "Weave between two bugs with mirror ricochets!",
            gridLines = listOf(
                "#######",
                "#S...\\#",
                "#..G..#",
                "##.#..#",
                "#..G..#",
                "#/G..P#",
                "#######"
            ),
            parMoves = 7,
            threeStarSeconds = 32,
            difficulty = 4,
            bugs = listOf(
                PatrolBugDef(
                    waypoints = listOf(GridPos(1, 2), GridPos(5, 2)),
                    tilesPerSecond = 2.35f,
                    startPhase = 0.0f
                ),
                PatrolBugDef(
                    waypoints = listOf(GridPos(5, 4), GridPos(1, 4)),
                    tilesPerSecond = 2.55f,
                    startPhase = 0.5f
                )
            )
        ),
        LevelDef(
            number = 14,
            world = WorldId.STARLIGHT_CITADEL,
            title = "Star Forge",
            tip = "Place the crate on the plate, dodge spikes, warp home!",
            gridLines = listOf(
                "#######",
                "#S.B.L#",
                "#.###.#",
                "#G!T!G#",
                "#.#U#.#",
                "#..P.K#",
                "#######"
            ),
            parMoves = 9,
            threeStarSeconds = 40,
            difficulty = 5,
            spikePeriodSec = 2.5f,
            bugs = listOf(
                PatrolBugDef(
                    waypoints = listOf(GridPos(1, 5), GridPos(5, 5)),
                    tilesPerSecond = 2.1f
                )
            )
        ),
        LevelDef(
            number = 15,
            world = WorldId.STARLIGHT_CITADEL,
            title = "Crown Finale",
            tip = "Master mirrors, switches, crates, spikes, and bugs!",
            gridLines = listOf(
                "#########",
                "#S.G.K.\\#",
                "#.#X###.#",
                "#G.B.L!G#",
                "###.#.#.#",
                "#..T#U..#",
                "#G.!...P#",
                "#########"
            ),
            parMoves = 10,
            threeStarSeconds = 52,
            difficulty = 5,
            spikePeriodSec = 2.4f,
            bugs = listOf(
                PatrolBugDef(
                    waypoints = listOf(GridPos(1, 5), GridPos(3, 5)),
                    tilesPerSecond = 2.4f
                ),
                PatrolBugDef(
                    waypoints = listOf(GridPos(6, 6), GridPos(2, 6)),
                    tilesPerSecond = 2.65f,
                    startPhase = 0.4f
                )
            )
        )
    )

    fun byNumber(number: Int): LevelDef =
        levels.firstOrNull { it.number == number } ?: levels.first()

    fun worldLevels(world: WorldId): List<LevelDef> =
        levels.filter { it.world == world }
}

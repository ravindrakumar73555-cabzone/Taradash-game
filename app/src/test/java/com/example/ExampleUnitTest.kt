package com.example

import com.example.game.LevelCatalog
import com.example.game.LevelSolver
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun allFifteenLevelsAreSolvable() {
        val failures = mutableListOf<String>()
        for (level in LevelCatalog.levels) {
            val width = level.gridLines.first().length
            assertTrue(
                "Level ${level.number} rows have inconsistent widths",
                level.gridLines.all { it.length == width }
            )
            val solution = LevelSolver.solve(level, maxStates = 60000)
            if (solution == null) {
                failures.add("Level ${level.number} (${level.title}) has NO solution!")
            } else {
                println("Level ${level.number} (${level.title}): optimal=${solution.size} moves, par=${level.parMoves}, path=$solution")
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun levelCatalogHasProgressiveDifficulty() {
        val world1Avg = LevelCatalog.levels.filter { it.world.index == 1 }.map { it.difficulty }.average()
        val world2Avg = LevelCatalog.levels.filter { it.world.index == 2 }.map { it.difficulty }.average()
        val world3Avg = LevelCatalog.levels.filter { it.world.index == 3 }.map { it.difficulty }.average()
        assertNotNull(world1Avg)
        assertTrue("Expected world difficulty to rise: $world1Avg <= $world2Avg <= $world3Avg", world1Avg < world2Avg && world2Avg < world3Avg)
    }
}

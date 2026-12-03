package com.example.domain.puzzle

import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Direction(val dr: Int, val dc: Int, val symbol: String) {
    UP(-1, 0, "↑"),
    RIGHT(0, 1, "→"),
    DOWN(1, 0, "↓"),
    LEFT(0, -1, "←");

    fun rotatedClockwise(): Direction = when (this) {
        UP -> RIGHT
        RIGHT -> DOWN
        DOWN -> LEFT
        LEFT -> UP
    }
}

sealed interface CellContent {
    data object Empty : CellContent
    data object StoneBlocker : CellContent
    data class Arrow(
        val id: Int,
        val direction: Direction,
        val lockRemaining: Int = 0, // Unlocks as arrows are cleared
        val isGoldenBonus: Boolean = false
    ) : CellContent
}

data class PuzzleBoard(
    val levelNumber: Int,
    val gridSize: Int,
    val cells: List<List<CellContent>>,
    val parMoves: Int,
    val totalArrows: Int,
    val difficultyLabel: String
)

data class MoveStep(
    val row: Int,
    val col: Int,
    val direction: Direction
)

object PuzzleEngine {

    /**
     * Generates a 100% deterministically solvable arrow puzzle using constructive reverse placement.
     * Any arrow placed at step i has a ray to the board boundary free of stone blockers and
     * free of arrows {i+1..k}, guaranteeing forward solvability in reverse placement order.
     */
    fun generateLevel(levelNumber: Int): PuzzleBoard {
        val safeLevel = levelNumber.coerceIn(1, 500)
        val gridSize = when {
            safeLevel <= 3 -> 3
            safeLevel <= 12 -> 4
            safeLevel <= 35 -> 5
            else -> 6
        }
        val targetArrows = when {
            safeLevel == 1 -> 4
            safeLevel == 2 -> 6
            safeLevel == 3 -> 7
            safeLevel <= 8 -> 8 + (safeLevel - 3)
            safeLevel <= 20 -> 12 + (safeLevel - 8) / 2
            safeLevel <= 50 -> 18 + (safeLevel - 20) / 4
            else -> min(gridSize * gridSize - 4, 24 + (safeLevel % 6))
        }.coerceAtMost(gridSize * gridSize - 1)

        val blockerCount = when {
            safeLevel < 5 -> 0
            safeLevel < 15 -> 1
            safeLevel < 35 -> 2
            else -> 3
        }

        val difficultyLabel = when {
            safeLevel <= 3 -> "Tutorial"
            safeLevel <= 10 -> "Initiate"
            safeLevel <= 25 -> "Tactician"
            safeLevel <= 60 -> "Master"
            else -> "Apex"
        }

        val rng = Random(safeLevel * 7919L + 104729L)
        val grid = Array(gridSize) { Array<CellContent>(gridSize) { CellContent.Empty } }

        // Place interior stone blockers (never on outer border corners so paths stay rich)
        var placedBlockers = 0
        var blockerTries = 0
        while (placedBlockers < blockerCount && blockerTries < 40) {
            blockerTries++
            val r = rng.nextInt(1, max(2, gridSize - 1))
            val c = rng.nextInt(1, max(2, gridSize - 1))
            if (grid[r][c] is CellContent.Empty) {
                grid[r][c] = CellContent.StoneBlocker
                placedBlockers++
            }
        }

        val placedOrder = mutableListOf<Pair<Int, Int>>() // reverse order: last placed = first cleared
        var nextId = 1

        // Constructive reverse placement:
        // Place arrows that will be cleared LAST first, then arrows that block them!
        var attempts = 0
        while (placedOrder.size < targetArrows && attempts < 500) {
            attempts++
            val candidates = mutableListOf<Triple<Int, Int, Direction>>()
            val blockingCandidates = mutableListOf<Triple<Int, Int, Direction>>()

            for (r in 0 until gridSize) {
                for (c in 0 until gridSize) {
                    if (grid[r][c] !is CellContent.Empty) continue
                    for (dir in Direction.entries) {
                        if (isRayClear(grid, gridSize, r, c, dir)) {
                            val candidate = Triple(r, c, dir)
                            if (doesCellLieOnAnyExistingRay(grid, gridSize, r, c)) {
                                blockingCandidates.add(candidate)
                            } else {
                                candidates.add(candidate)
                            }
                        }
                    }
                }
            }

            val pool = if (blockingCandidates.isNotEmpty() && rng.nextFloat() < 0.72f) {
                blockingCandidates
            } else {
                candidates
            }

            if (pool.isEmpty()) break
            val (r, c, dir) = pool[rng.nextInt(pool.size)]
            val isGolden = safeLevel >= 4 && placedOrder.size == targetArrows / 2
            grid[r][c] = CellContent.Arrow(
                id = nextId++,
                direction = dir,
                lockRemaining = 0,
                isGoldenBonus = isGolden
            )
            placedOrder.add(r to c)
        }

        // Assign progressive lock mechanics to a subset of arrows cleared later (levels 8+)
        // Since placedOrder[0] is cleared LAST, earlier indices in placedOrder are cleared later in forward play.
        if (safeLevel >= 8 && placedOrder.size >= 5) {
            val totalPlaced = placedOrder.size
            // placedOrder[i] is cleared after (totalPlaced - 1 - i) arrows have already cleared!
            for (i in 0 until min(2, totalPlaced / 3)) {
                val (r, c) = placedOrder[i]
                val arrow = grid[r][c] as? CellContent.Arrow ?: continue
                val clearedBeforeThis = totalPlaced - 1 - i
                val lockCount = min(3, max(1, clearedBeforeThis / 2))
                grid[r][c] = arrow.copy(lockRemaining = lockCount)
            }
        }

        val count = placedOrder.size.coerceAtLeast(1)
        return PuzzleBoard(
            levelNumber = safeLevel,
            gridSize = gridSize,
            cells = grid.map { row -> row.toList() },
            parMoves = count,
            totalArrows = count,
            difficultyLabel = difficultyLabel
        )
    }

    fun isRayClear(
        grid: Array<Array<CellContent>>,
        gridSize: Int,
        row: Int,
        col: Int,
        dir: Direction
    ): Boolean {
        var r = row + dir.dr
        var c = col + dir.dc
        while (r in 0 until gridSize && c in 0 until gridSize) {
            if (grid[r][c] !is CellContent.Empty) return false
            r += dir.dr
            c += dir.dc
        }
        return true
    }

    fun canArrowLaunch(board: PuzzleBoard, row: Int, col: Int): Boolean {
        val cell = board.cells.getOrNull(row)?.getOrNull(col) as? CellContent.Arrow ?: return false
        if (cell.lockRemaining > 0) return false
        var r = row + cell.direction.dr
        var c = col + cell.direction.dc
        while (r in 0 until board.gridSize && c in 0 until board.gridSize) {
            if (board.cells[r][c] !is CellContent.Empty) return false
            r += cell.direction.dr
            c += cell.direction.dc
        }
        return true
    }

    fun launchArrow(board: PuzzleBoard, row: Int, col: Int): Pair<PuzzleBoard, CellContent.Arrow>? {
        val arrow = board.cells.getOrNull(row)?.getOrNull(col) as? CellContent.Arrow ?: return null
        if (!canArrowLaunch(board, row, col)) return null

        val newCells = board.cells.mapIndexed { rIdx, rowList ->
            rowList.mapIndexed { cIdx, cell ->
                when {
                    rIdx == row && cIdx == col -> CellContent.Empty
                    cell is CellContent.Arrow && cell.lockRemaining > 0 ->
                        cell.copy(lockRemaining = (cell.lockRemaining - 1).coerceAtLeast(0))
                    else -> cell
                }
            }
        }
        return board.copy(cells = newCells) to arrow
    }

    fun findHintMove(board: PuzzleBoard): Pair<Int, Int>? {
        for (r in 0 until board.gridSize) {
            for (c in 0 until board.gridSize) {
                if (canArrowLaunch(board, r, c)) return r to c
            }
        }
        return null
    }

    fun remainingArrowsCount(board: PuzzleBoard): Int {
        var count = 0
        for (row in board.cells) {
            for (cell in row) {
                if (cell is CellContent.Arrow) count++
            }
        }
        return count
    }

    private fun doesCellLieOnAnyExistingRay(
        grid: Array<Array<CellContent>>,
        gridSize: Int,
        targetR: Int,
        targetC: Int
    ): Boolean {
        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                val arrow = grid[r][c] as? CellContent.Arrow ?: continue
                var cr = r + arrow.direction.dr
                var cc = c + arrow.direction.dc
                while (cr in 0 until gridSize && cc in 0 until gridSize) {
                    if (cr == targetR && cc == targetC) return true
                    cr += arrow.direction.dr
                    cc += arrow.direction.dc
                }
            }
        }
        return false
    }

    fun calculateScore(
        levelNumber: Int,
        parMoves: Int,
        movesUsed: Int,
        elapsedSec: Int,
        bestCombo: Int,
        goldenCleared: Int
    ): Int {
        val base = 250 + levelNumber * 45
        val accuracyBonus = max(0, (parMoves - max(0, movesUsed - parMoves) * 2)) * 25
        val speedBonus = max(0, 180 - elapsedSec * 2)
        val comboBonus = bestCombo * 30
        val goldenBonus = goldenCleared * 120
        return (base + accuracyBonus + speedBonus + comboBonus + goldenBonus).coerceIn(100, 49000)
    }

    fun calculateStars(parMoves: Int, movesUsed: Int): Int = when {
        movesUsed <= parMoves + 1 -> 3
        movesUsed <= parMoves + 4 -> 2
        else -> 1
    }

    /**
     * Anti-cheat SHA-256 solution proof & profile integrity digest.
     */
    fun computeSolutionProof(
        userId: String,
        levelNumber: Int,
        movesUsed: Int,
        elapsedSec: Int,
        moveHistory: List<MoveStep>
    ): String {
        val payload = buildString {
            append(userId).append(':').append(levelNumber).append(':')
            append(movesUsed).append(':').append(elapsedSec).append(':')
            moveHistory.forEach { append("${it.row}${it.col}${it.direction.name.first()}") }
        }
        return sha256Hex(payload)
    }

    fun computeProfileIntegrityDigest(
        userId: String,
        totalScore: Int,
        highestLevel: Int,
        coins: Int,
        gems: Int
    ): String {
        return sha256Hex("AD_V1:$userId:$totalScore:$highestLevel:$coins:$gems")
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}

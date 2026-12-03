package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.puzzle.PuzzleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Arrow Drift", appName)
    }

    @Test
    fun `all generated levels 1 to 40 are 100 percent solvable via hint solver`() {
        for (lvl in 1..40) {
            var board = PuzzleEngine.generateLevel(lvl)
            val initialCount = PuzzleEngine.remainingArrowsCount(board)
            assertTrue("Level $lvl should have arrows", initialCount > 0)

            var steps = 0
            while (PuzzleEngine.remainingArrowsCount(board) > 0 && steps < 100) {
                val hint = PuzzleEngine.findHintMove(board)
                assertNotNull("Level $lvl stuck at step $steps", hint)
                val result = PuzzleEngine.launchArrow(board, hint!!.first, hint.second)
                assertNotNull("Hint move failed on level $lvl", result)
                board = result!!.first
                steps++
            }
            assertEquals("Level $lvl should clear completely", 0, PuzzleEngine.remainingArrowsCount(board))
        }
    }
}

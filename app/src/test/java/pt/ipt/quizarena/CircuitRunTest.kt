package pt.ipt.quizarena

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CircuitRunTest {
    private val config = Circuit(
        energyPoints = (1..3).map { EnergyPoint("e$it", 0.5, 0.5, 0.08) },
        goal = Target(0.5, 0.5, 0.08),
        holdMs = 200,
    )

    @Test
    fun activatesNodesInOrderAndRequiresSeparateHoldAtGoal() {
        val run = CircuitRun(config)
        val frames = (0L..1000L step 50).associateWith { run.step(it, 0f, 0f) }
        assertTrue(frames.getValue(150).active.isEmpty())
        assertEquals(listOf("e1"), frames.getValue(200).active)
        assertEquals(listOf("e1", "e2"), frames.getValue(450).active)
        assertEquals(listOf("e1", "e2", "e3"), frames.getValue(700).active)
        assertFalse(frames.getValue(900).done)
        assertTrue(frames.getValue(950).done)

        val sounds = frames.values.zipWithNext { before, after -> after.soundSince(before) }.filterNotNull()
        assertEquals(
            List(3) { CircuitSound.NODE_ACTIVATED } + CircuitSound.COMPLETED,
            sounds,
        )
    }

    @Test
    fun interruptedHoldIsRestarted() {
        val run = CircuitRun(config)
        for (now in 0L..150L step 50) run.step(now, 0f, 0f)
        run.pause()
        for (now in 200L..350L step 50) run.step(now, 0f, 0f)
        assertTrue(run.frame.active.isEmpty())
        assertEquals(listOf("e1"), run.step(400, 0f, 0f).active)
    }

    @Test
    fun subsequentNodeIsIgnoredUntilFirstIsVisited() {
        val firstFarAway = config.copy(energyPoints = listOf(
            EnergyPoint("e1", 0.95, 0.95, 0.08),
            config.energyPoints[1],
            config.energyPoints[2],
        ))
        val run = CircuitRun(firstFarAway)
        for (now in 0L..1000L step 50) run.step(now, 0f, 0f)
        assertTrue(run.frame.active.isEmpty())
        assertFalse(run.frame.done)
    }

    @Test
    fun fullTiltRespectsReducedSpeedLimit() {
        val run = CircuitRun(config)
        for (now in 0L..400L step 20) run.step(now, 9.8f, -9.8f)
        val before = run.frame
        val after = run.step(420, 9.8f, -9.8f)

        val expectedDistance = 0.56 * 0.020
        assertEquals(expectedDistance, after.x - before.x, 0.0001)
        assertEquals(expectedDistance, before.y - after.y, 0.0001)
    }

    @Test
    fun strongerSensitivityMovesFartherAtTheSameTilt() {
        val positions = CircuitSensitivity.entries.associateWith { sensitivity ->
            val run = CircuitRun(config)
            for (now in 0L..400L step 20) run.step(now, 3f, 0f, sensitivity)
            run.frame.x
        }

        val low = positions.getValue(CircuitSensitivity.LOW)
        val normal = positions.getValue(CircuitSensitivity.NORMAL)
        val high = positions.getValue(CircuitSensitivity.HIGH)
        assertTrue(low > 0.5)
        assertTrue(low < normal)
        assertTrue(normal < high)
    }

    @Test
    fun keyboardMovesOnBothAxesAndStopsAfterRelease() {
        val run = CircuitRun(config)
        val keyboard = CircuitKeyboard()
        keyboard.setPressed(CircuitArrow.LEFT, true)
        keyboard.setPressed(CircuitArrow.UP, true)
        for (now in 0L..300L step 20) run.step(now, keyboard.tiltX, keyboard.tiltY)
        assertTrue(run.frame.x < 0.5)
        assertTrue(run.frame.y < 0.5)

        keyboard.setPressed(CircuitArrow.LEFT, false)
        keyboard.setPressed(CircuitArrow.UP, false)
        for (now in 320L..900L step 20) run.step(now, keyboard.tiltX, keyboard.tiltY)
        val stopped = run.frame
        val next = run.step(920, keyboard.tiltX, keyboard.tiltY)
        assertEquals(stopped.x, next.x, 0.0001)
        assertEquals(stopped.y, next.y, 0.0001)
    }

    @Test
    fun opposingArrowsCancelAndClearReleasesAllKeys() {
        val keyboard = CircuitKeyboard()
        keyboard.setPressed(CircuitArrow.LEFT, true)
        keyboard.setPressed(CircuitArrow.RIGHT, true)
        keyboard.setPressed(CircuitArrow.DOWN, true)
        assertEquals(0f, keyboard.tiltX, 0f)
        assertTrue(keyboard.tiltY > 0f)
        keyboard.clear()
        assertEquals(0f, keyboard.tiltX, 0f)
        assertEquals(0f, keyboard.tiltY, 0f)
    }

    @Test
    fun movementStaysInNormalizedRange() {
        val run = CircuitRun(config)
        for (now in 0L..2000L step 20) run.step(now, 9.8f, -9.8f)
        assertEquals(1.0, run.frame.x, 0.0)
        assertEquals(0.0, run.frame.y, 0.0)
    }
}

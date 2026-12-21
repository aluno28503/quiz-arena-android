package pt.ipt.quizarena

internal enum class CircuitArrow { LEFT, RIGHT, UP, DOWN }

internal class CircuitKeyboard {
    private val pressed = mutableSetOf<CircuitArrow>()

    val tiltX: Float get() = axis(CircuitArrow.LEFT, CircuitArrow.RIGHT)
    val tiltY: Float get() = axis(CircuitArrow.UP, CircuitArrow.DOWN)

    fun setPressed(arrow: CircuitArrow, down: Boolean) {
        if (down) pressed.add(arrow) else pressed.remove(arrow)
    }

    fun clear() {
        pressed.clear()
    }

    private fun axis(negative: CircuitArrow, positive: CircuitArrow): Float {
        val backward = if (negative in pressed) -6f else 0f
        val forward = if (positive in pressed) 6f else 0f
        return backward + forward
    }
}

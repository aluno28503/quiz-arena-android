package pt.ipt.quizarena

internal enum class CircuitSensitivity(val label: String, val speedScale: Double) {
    LOW("Baixa", 0.5),
    NORMAL("Normal", 0.7),
    HIGH("Alta", 1.0),
}

internal enum class CircuitSound { NODE_ACTIVATED, COMPLETED }

internal data class CircuitFrame(
    val x: Double = 0.5,
    val y: Double = 0.5,
    val active: List<String> = emptyList(),
    val holdFraction: Float = 0f,
    val done: Boolean = false,
) {
    fun soundSince(previous: CircuitFrame): CircuitSound? = when {
        done && !previous.done -> CircuitSound.COMPLETED
        active.size > previous.active.size -> CircuitSound.NODE_ACTIVATED
        else -> null
    }
}

internal class CircuitRun(private val circuit: Circuit) {
    var frame = CircuitFrame()
        private set
    private var lastTime: Long? = null
    private var enteredAt: Long? = null
    private var speedX = 0.0
    private var speedY = 0.0

    fun pause() {
        lastTime = null
        enteredAt = null
        speedX = 0.0
        speedY = 0.0
        frame = frame.copy(holdFraction = 0f)
    }

    fun step(
        now: Long,
        tiltX: Float,
        tiltY: Float,
        sensitivity: CircuitSensitivity = CircuitSensitivity.NORMAL,
    ): CircuitFrame {
        if (frame.done) return frame
        val dt = (now - (lastTime ?: now)).coerceAtLeast(0)
        if (dt > 150) pause()
        lastTime = now
        val seconds = dt.coerceAtMost(40) / 1000.0
        val blend = (seconds * 13.0).coerceIn(0.0, 1.0)
        speedX += (velocity(tiltX, sensitivity.speedScale) - speedX) * blend
        speedY += (velocity(tiltY, sensitivity.speedScale) - speedY) * blend
        val x = (frame.x + speedX * seconds).coerceIn(0.0, 1.0)
        val y = (frame.y + speedY * seconds).coerceIn(0.0, 1.0)
        val next = circuit.energyPoints.getOrNull(frame.active.size)
        val target = next?.target() ?: circuit.goal
        var active = frame.active
        var fraction = 0f
        var done = false
        if (target.contains(x, y)) {
            val entered = enteredAt ?: now.also { enteredAt = it }
            val timeInside = now - entered
            fraction = (timeInside.toDouble() / circuit.holdMs).coerceIn(0.0, 1.0).toFloat()
            if (timeInside >= circuit.holdMs) {
                if (next == null) {
                    done = true
                } else {
                    active = active + next.id
                    fraction = 0f
                }
                enteredAt = null
            }
        } else {
            enteredAt = null
        }
        frame = CircuitFrame(x, y, active, fraction, done)
        return frame
    }

    private fun velocity(tilt: Float, speedScale: Double): Double {
        val deadZone = 0.22
        val linear = (kotlin.math.abs(tilt.toDouble()) - deadZone).coerceAtLeast(0.0)
        val speed = (linear / 7.0).coerceAtMost(0.8) * speedScale
        return kotlin.math.sign(tilt.toDouble()) * speed
    }
}

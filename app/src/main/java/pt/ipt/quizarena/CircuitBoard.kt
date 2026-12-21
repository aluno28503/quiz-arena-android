package pt.ipt.quizarena

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.isActive

@Composable
internal fun CircuitBoard(circuit: Circuit, index: Int, model: ArenaViewModel) {
    val context = LocalContext.current
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    val manager = remember(context) { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember(manager) { manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    var available by remember(index, sensor) { mutableStateOf(sensor != null) }
    LaunchedEffect(owner, view, index, sensor) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var tiltX = 0f
            var tiltY = 0f
            var hasReading = false
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values[0]
                    val y = event.values[1]
                    when (view.display?.rotation) {
                        Surface.ROTATION_90 -> {
                            tiltX = y
                            tiltY = x
                        }
                        Surface.ROTATION_180 -> {
                            tiltX = x
                            tiltY = -y
                        }
                        Surface.ROTATION_270 -> {
                            tiltX = -y
                            tiltY = -x
                        }
                        else -> {
                            tiltX = -x
                            tiltY = y
                        }
                    }
                    hasReading = tiltX.isFinite() && tiltY.isFinite()
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            val registered = sensor != null && manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
            available = registered
            try {
                while (isActive) {
                    withFrameNanos {
                        model.updateCircuit(
                            index,
                            tiltX.takeIf { hasReading },
                            tiltY.takeIf { hasReading },
                            SystemClock.elapsedRealtime(),
                        )
                    }
                }
            } finally {
                if (registered) manager.unregisterListener(listener)
                model.pauseCircuit(index)
            }
        }
    }

    val frame by model.frame.collectAsStateWithLifecycle()
    val sensitivity by model.circuitSensitivity.collectAsStateWithLifecycle()
    val keyboardEnabled by model.circuitKeyboardEnabled.collectAsStateWithLifecycle()
    val next = frame.active.size
    val shape = RoundedCornerShape(22.dp)
    val measure = rememberTextMeasurer()
    val border = MaterialTheme.colorScheme.outlineVariant
    val target = if (next >= circuit.energyPoints.size) "à meta" else "ao nó ${next + 1}"
    val status = when {
        keyboardEnabled -> "Usa ↑ ↓ ← → para mover a esfera até $target e mantém-na no interior."
        !available -> "Acelerómetro indisponível. Usa as setas do teclado para jogar."
        next >= circuit.energyPoints.size -> "Mantém a esfera na meta."
        else -> "Inclina o telemóvel até ao nó ${next + 1} e mantém a esfera no interior."
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Sensibilidade", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            if (available || !keyboardEnabled) {
                TextButton(onClick = { model.selectCircuitKeyboard(!keyboardEnabled) }) {
                    Text(if (keyboardEnabled) "Usar inclinação" else "Usar setas")
                }
            }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val options = CircuitSensitivity.entries
            options.forEachIndexed { optionIndex, option ->
                SegmentedButton(
                    selected = sensitivity == option,
                    onClick = { model.selectCircuitSensitivity(option) },
                    shape = SegmentedButtonDefaults.itemShape(optionIndex, options.size),
                    label = { Text(option.label) },
                )
            }
        }
    }
    Text("Nós ativados · $next / ${circuit.energyPoints.size}", color = Mint)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val widthFraction = if (maxWidth > 420.dp) 0.85f else 1f
        Canvas(
            Modifier.fillMaxWidth(widthFraction).aspectRatio(1f)
                .clip(shape).background(Field).border(1.dp, border, shape)
                .semantics { contentDescription = "Arena do circuito. $status" },
        ) {
            drawRect(Brush.radialGradient(listOf(Color(0xFF223E35), Field)))
            for (step in 1..11) {
                val x = size.width * step / 12
                val y = size.height * step / 12
                drawLine(border.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height))
                drawLine(border.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y))
            }
            circuit.energyPoints.forEachIndexed { order, point ->
                val color = when {
                    order < next -> Lime
                    order == next -> Mint
                    else -> Muted
                }
                zone(point.target(), color, if (order == next) frame.holdFraction else 0f)
                val label = measure.measure(
                    text = if (order < next) "✓" else "${order + 1}",
                    style = TextStyle(color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                )
                val center = at(point.x, point.y)
                drawText(label, topLeft = Offset(center.x - label.size.width / 2f, center.y - label.size.height / 2f))
            }
            val goal = at(circuit.goal.x, circuit.goal.y)
            zone(circuit.goal, Gold, if (next == circuit.energyPoints.size) frame.holdFraction else 0f)
            val marker = measure.measure("M", TextStyle(color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Black))
            drawText(marker, topLeft = Offset(goal.x - marker.size.width / 2f, goal.y - marker.size.height / 2f))
            val ball = at(frame.x, frame.y)
            drawCircle(Mint.copy(alpha = 0.22f), radius = 12.dp.toPx(), center = ball)
            drawCircle(Ink, radius = 7.dp.toPx(), center = ball)
        }
    }
    LinearProgressIndicator(progress = { frame.holdFraction }, modifier = Modifier.fillMaxWidth())
    Text(status, color = if (available || keyboardEnabled) Muted else Gold, style = MaterialTheme.typography.bodyMedium)
}

private fun DrawScope.at(x: Double, y: Double) = Offset((x * size.width).toFloat(), (y * size.height).toFloat())

private fun DrawScope.zone(target: Target, color: Color, fraction: Float) {
    val center = at(target.x, target.y)
    val rx = (target.radius * size.width).toFloat()
    val ry = (target.radius * size.height).toFloat()
    val position = Offset(center.x - rx, center.y - ry)
    val bounds = Size(rx * 2, ry * 2)
    drawOval(color.copy(alpha = 0.13f), position, bounds)
    drawOval(color, position, bounds, style = Stroke(width = 1.5.dp.toPx()))
    if (fraction > 0) {
        drawArc(color, -90f, fraction * 360f, false, position, bounds, style = Stroke(width = 3.dp.toPx()))
    }
}

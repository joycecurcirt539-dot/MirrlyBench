package com.mirrly.bench.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BenchEmblemGlyph(colors: BenchColors, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 1.9.dp.toPx()
        drawArc(
            color = colors.slotA,
            startAngle = 155f,
            sweepAngle = 230f,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawLine(
            color = colors.slotB,
            start = Offset(w * 0.5f, h * 0.54f),
            end = Offset(w * 0.84f, h * 0.24f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        path.reset()
        path.moveTo(w * 0.5f, h * 0.64f)
        path.lineTo(w * 0.33f, h * 0.92f)
        path.lineTo(w * 0.67f, h * 0.92f)
        path.close()
        drawPath(path, color = colors.accent)
    }
}

@Composable
fun NavBenchIcon(color: Color, active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val sw = (if (active) 1.7.dp else 1.4.dp).toPx()
        drawArc(
            color = color,
            startAngle = 150f,
            sweepAngle = 240f,
            useCenter = false,
            topLeft = Offset(w * 0.1f, h * 0.12f),
            size = Size(w * 0.8f, h * 0.8f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawLine(
            color = color,
            start = Offset(w * 0.5f, h * 0.55f),
            end = Offset(w * 0.76f, h * 0.30f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = color,
            radius = 1.4.dp.toPx(),
            center = Offset(w * 0.5f, h * 0.55f)
        )
    }
}

@Composable
fun NavEnginesIcon(color: Color, active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val sw = (if (active) 1.7.dp else 1.4.dp).toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.24f, h * 0.24f),
            size = Size(w * 0.52f, h * 0.52f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.40f, h * 0.40f),
            size = Size(w * 0.20f, h * 0.20f),
            cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
            style = Stroke(width = sw * 0.85f)
        )
        val pins = floatArrayOf(0.38f, 0.62f)
        for (p in pins) {
            drawLine(color, Offset(w * p, h * 0.08f), Offset(w * p, h * 0.22f), sw, StrokeCap.Round)
            drawLine(color, Offset(w * p, h * 0.78f), Offset(w * p, h * 0.92f), sw, StrokeCap.Round)
            drawLine(color, Offset(w * 0.08f, h * p), Offset(w * 0.22f, h * p), sw, StrokeCap.Round)
            drawLine(color, Offset(w * 0.78f, h * p), Offset(w * 0.92f, h * p), sw, StrokeCap.Round)
        }
    }
}

@Composable
fun NavReportIcon(color: Color, active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val sw = (if (active) 1.7.dp else 1.4.dp).toPx()
        drawLine(color, Offset(w * 0.14f, h * 0.84f), Offset(w * 0.86f, h * 0.84f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.26f, h * 0.72f), Offset(w * 0.26f, h * 0.52f), sw * 1.15f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.72f), Offset(w * 0.50f, h * 0.26f), sw * 1.15f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.74f, h * 0.72f), Offset(w * 0.74f, h * 0.40f), sw * 1.15f, StrokeCap.Round)
    }
}

@Composable
fun NavHistoryIcon(color: Color, active: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val sw = (if (active) 1.7.dp else 1.4.dp).toPx()
        drawCircle(
            color = color,
            radius = w * 0.37f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = sw)
        )
        drawLine(color, Offset(w * 0.5f, h * 0.30f), Offset(w * 0.5f, h * 0.52f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.67f, h * 0.61f), sw, StrokeCap.Round)
    }
}

@Composable
fun ChevronIcon(expanded: Boolean, color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    val rot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "chevronRot"
    )
    val path = remember { Path() }
    Canvas(
        modifier = modifier
            .size(sizeDp)
            .graphicsLayer { rotationZ = rot }
    ) {
        val w = size.width
        val h = size.height
        path.reset()
        path.moveTo(w * 0.22f, h * 0.36f)
        path.lineTo(w * 0.50f, h * 0.66f)
        path.lineTo(w * 0.78f, h * 0.36f)
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun PlayIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        path.reset()
        path.moveTo(w * 0.28f, h * 0.20f)
        path.lineTo(w * 0.80f, h * 0.50f)
        path.lineTo(w * 0.28f, h * 0.80f)
        path.close()
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun StopIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.24f, h * 0.24f),
            size = Size(w * 0.52f, h * 0.52f),
            cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}

@Composable
fun PlusIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.6.dp.toPx()
        drawLine(color, Offset(w * 0.5f, h * 0.20f), Offset(w * 0.5f, h * 0.80f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.20f, h * 0.5f), Offset(w * 0.80f, h * 0.5f), sw, StrokeCap.Round)
    }
}

@Composable
fun PackageIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.5.dp.toPx()
        path.reset()
        path.moveTo(w * 0.5f, h * 0.14f)
        path.lineTo(w * 0.84f, h * 0.32f)
        path.lineTo(w * 0.84f, h * 0.68f)
        path.lineTo(w * 0.5f, h * 0.86f)
        path.lineTo(w * 0.16f, h * 0.68f)
        path.lineTo(w * 0.16f, h * 0.32f)
        path.close()
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.16f, h * 0.32f), Offset(w * 0.5f, h * 0.50f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.84f, h * 0.32f), Offset(w * 0.5f, h * 0.50f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.5f, h * 0.50f), Offset(w * 0.5f, h * 0.86f), sw, StrokeCap.Round)
    }
}

@Composable
fun LinkIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.5.dp.toPx()
        drawArc(
            color = color,
            startAngle = 90f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.30f),
            size = Size(w * 0.38f, h * 0.40f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = 270f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.48f, h * 0.30f),
            size = Size(w * 0.38f, h * 0.40f),
            style = Stroke(width = sw, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.34f, h * 0.5f), Offset(w * 0.66f, h * 0.5f), sw, StrokeCap.Round)
    }
}

@Composable
fun CopyIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.5.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.34f, h * 0.34f),
            size = Size(w * 0.50f, h * 0.52f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
            style = Stroke(width = sw, join = StrokeJoin.Round)
        )
        path.reset()
        path.moveTo(w * 0.64f, h * 0.30f)
        path.lineTo(w * 0.64f, h * 0.16f)
        path.lineTo(w * 0.18f, h * 0.16f)
        path.lineTo(w * 0.18f, h * 0.66f)
        path.lineTo(w * 0.30f, h * 0.66f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CheckIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        path.reset()
        path.moveTo(w * 0.20f, h * 0.52f)
        path.lineTo(w * 0.42f, h * 0.74f)
        path.lineTo(w * 0.82f, h * 0.28f)
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun ExportIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.5.dp.toPx()
        path.reset()
        path.moveTo(w * 0.20f, h * 0.62f)
        path.lineTo(w * 0.20f, h * 0.82f)
        path.lineTo(w * 0.80f, h * 0.82f)
        path.lineTo(w * 0.80f, h * 0.62f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.50f, h * 0.18f), sw, StrokeCap.Round)
        path.reset()
        path.moveTo(w * 0.34f, h * 0.34f)
        path.lineTo(w * 0.50f, h * 0.18f)
        path.lineTo(w * 0.66f, h * 0.34f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ImportIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.5.dp.toPx()
        path.reset()
        path.moveTo(w * 0.20f, h * 0.62f)
        path.lineTo(w * 0.20f, h * 0.82f)
        path.lineTo(w * 0.80f, h * 0.82f)
        path.lineTo(w * 0.80f, h * 0.62f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.58f), sw, StrokeCap.Round)
        path.reset()
        path.moveTo(w * 0.34f, h * 0.42f)
        path.lineTo(w * 0.50f, h * 0.58f)
        path.lineTo(w * 0.66f, h * 0.42f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CompareIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.5.dp.toPx()
        drawLine(color, Offset(w * 0.20f, h * 0.34f), Offset(w * 0.80f, h * 0.34f), sw, StrokeCap.Round)
        path.reset()
        path.moveTo(w * 0.64f, h * 0.18f)
        path.lineTo(w * 0.80f, h * 0.34f)
        path.lineTo(w * 0.64f, h * 0.50f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.80f, h * 0.68f), Offset(w * 0.20f, h * 0.68f), sw, StrokeCap.Round)
        path.reset()
        path.moveTo(w * 0.36f, h * 0.52f)
        path.lineTo(w * 0.20f, h * 0.68f)
        path.lineTo(w * 0.36f, h * 0.84f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CloseIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 12.dp) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.5.dp.toPx()
        drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), sw, StrokeCap.Round)
    }
}

@Composable
fun TrashIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 13.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.4.dp.toPx()
        drawLine(color, Offset(w * 0.20f, h * 0.28f), Offset(w * 0.80f, h * 0.28f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.40f, h * 0.16f), Offset(w * 0.60f, h * 0.16f), sw, StrokeCap.Round)
        path.reset()
        path.moveTo(w * 0.28f, h * 0.32f)
        path.lineTo(w * 0.32f, h * 0.82f)
        path.lineTo(w * 0.68f, h * 0.82f)
        path.lineTo(w * 0.72f, h * 0.32f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun ThermometerIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 11.dp) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.3.dp.toPx()
        drawLine(color, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.64f), sw, StrokeCap.Round)
        drawCircle(color, radius = w * 0.21f, center = Offset(w * 0.5f, h * 0.74f), style = Stroke(width = sw))
        drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.74f))
    }
}

@Composable
fun BatteryIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 11.dp) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.25.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.28f),
            size = Size(w * 0.68f, h * 0.44f),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            style = Stroke(width = sw)
        )
        drawLine(color, Offset(w * 0.86f, h * 0.42f), Offset(w * 0.86f, h * 0.58f), sw, StrokeCap.Round)
    }
}

@Composable
fun CpuIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 11.dp) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.25.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.24f, h * 0.24f),
            size = Size(w * 0.52f, h * 0.52f),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            style = Stroke(width = sw)
        )
        drawLine(color, Offset(w * 0.5f, h * 0.08f), Offset(w * 0.5f, h * 0.22f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.5f, h * 0.78f), Offset(w * 0.5f, h * 0.92f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.08f, h * 0.5f), Offset(w * 0.22f, h * 0.5f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.78f, h * 0.5f), Offset(w * 0.92f, h * 0.5f), sw, StrokeCap.Round)
    }
}

@Composable
fun SunIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 13.dp) {
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val c = Offset(w * 0.5f, h * 0.5f)
        val sw = 1.4.dp.toPx()
        drawCircle(color, radius = w * 0.20f, center = c, style = Stroke(width = sw))
        for (i in 0 until 8) {
            val a = i * (PI / 4.0)
            val r1 = w * 0.30f
            val r2 = w * 0.42f
            drawLine(
                color = color,
                start = Offset(c.x + (cos(a) * r1).toFloat(), c.y + (sin(a) * r1).toFloat()),
                end = Offset(c.x + (cos(a) * r2).toFloat(), c.y + (sin(a) * r2).toFloat()),
                strokeWidth = sw,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun MoonIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 13.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.45.dp.toPx()
        path.reset()
        path.moveTo(w * 0.62f, h * 0.16f)
        path.cubicTo(w * 0.28f, h * 0.18f, w * 0.16f, h * 0.56f, w * 0.34f, h * 0.76f)
        path.cubicTo(w * 0.52f, h * 0.92f, w * 0.84f, h * 0.80f, w * 0.84f, h * 0.58f)
        path.cubicTo(w * 0.60f, h * 0.68f, w * 0.44f, h * 0.42f, w * 0.62f, h * 0.16f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun TrophyIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 15.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.5.dp.toPx()
        path.reset()
        path.moveTo(w * 0.28f, h * 0.18f)
        path.lineTo(w * 0.72f, h * 0.18f)
        path.lineTo(w * 0.66f, h * 0.50f)
        path.cubicTo(w * 0.62f, h * 0.62f, w * 0.38f, h * 0.62f, w * 0.34f, h * 0.50f)
        path.close()
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.50f, h * 0.60f), Offset(w * 0.50f, h * 0.80f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.32f, h * 0.82f), Offset(w * 0.68f, h * 0.82f), sw, StrokeCap.Round)
        drawArc(color, 90f, 180f, false, Offset(w * 0.14f, h * 0.22f), Size(w * 0.16f, h * 0.22f), style = Stroke(sw, cap = StrokeCap.Round))
        drawArc(color, 270f, 180f, false, Offset(w * 0.70f, h * 0.22f), Size(w * 0.16f, h * 0.22f), style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
fun BulbIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 14.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.45.dp.toPx()
        path.reset()
        path.moveTo(w * 0.38f, h * 0.66f)
        path.cubicTo(w * 0.24f, h * 0.54f, w * 0.24f, h * 0.20f, w * 0.50f, h * 0.18f)
        path.cubicTo(w * 0.76f, h * 0.20f, w * 0.76f, h * 0.54f, w * 0.62f, h * 0.66f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round))
        drawLine(color, Offset(w * 0.40f, h * 0.75f), Offset(w * 0.60f, h * 0.75f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.43f, h * 0.84f), Offset(w * 0.57f, h * 0.84f), sw, StrokeCap.Round)
    }
}

@Composable
fun BoltIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 13.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.45.dp.toPx()
        path.reset()
        path.moveTo(w * 0.56f, h * 0.14f)
        path.lineTo(w * 0.24f, h * 0.54f)
        path.lineTo(w * 0.48f, h * 0.54f)
        path.lineTo(w * 0.42f, h * 0.86f)
        path.lineTo(w * 0.76f, h * 0.44f)
        path.lineTo(w * 0.52f, h * 0.44f)
        path.close()
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun FlameIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 13.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.45.dp.toPx()
        path.reset()
        path.moveTo(w * 0.52f, h * 0.16f)
        path.cubicTo(w * 0.78f, h * 0.36f, w * 0.80f, h * 0.78f, w * 0.50f, h * 0.84f)
        path.cubicTo(w * 0.20f, h * 0.78f, w * 0.22f, h * 0.44f, w * 0.40f, h * 0.32f)
        path.cubicTo(w * 0.42f, h * 0.44f, w * 0.52f, h * 0.44f, w * 0.52f, h * 0.16f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun SpeedIcon(color: Color, modifier: Modifier = Modifier, sizeDp: Dp = 13.dp) {
    val path = remember { Path() }
    Canvas(modifier = modifier.size(sizeDp)) {
        val w = size.width
        val h = size.height
        val sw = 1.45.dp.toPx()
        path.reset()
        path.moveTo(w * 0.20f, h * 0.50f)
        path.lineTo(w * 0.46f, h * 0.26f)
        path.lineTo(w * 0.46f, h * 0.42f)
        path.lineTo(w * 0.82f, h * 0.42f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        path.reset()
        path.moveTo(w * 0.80f, h * 0.58f)
        path.lineTo(w * 0.54f, h * 0.82f)
        path.lineTo(w * 0.54f, h * 0.66f)
        path.lineTo(w * 0.18f, h * 0.66f)
        drawPath(path, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

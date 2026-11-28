package bi.mwalimu.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun MicGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.36f, h * 0.1f),
            size = Size(w * 0.28f, h * 0.48f),
            cornerRadius = CornerRadius(w * 0.14f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.21f, h * 0.34f),
            size = Size(w * 0.58f, h * 0.4f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.74f),
            end = Offset(w * 0.5f, h * 0.9f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.35f, h * 0.9f),
            end = Offset(w * 0.65f, h * 0.9f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun SendGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.13f, h * 0.5f)
            lineTo(w * 0.86f, h * 0.16f)
            lineTo(w * 0.63f, h * 0.84f)
            lineTo(w * 0.5f, h * 0.59f)
            close()
        }
        drawPath(path, tint)
    }
}

@Composable
fun ChatBubbleGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
    filled: Boolean = false,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        val radius = CornerRadius(w * 0.2f)
        val left = w * 0.12f
        val top = h * 0.16f
        val width = w * 0.76f
        val height = h * 0.58f
        drawRoundRect(
            color = tint,
            topLeft = Offset(left, top),
            size = Size(width, height),
            cornerRadius = radius,
            style = if (filled) Fill else Stroke(width = stroke),
        )
        if (filled) {
            val tail = Path().apply {
                moveTo(w * 0.3f, h * 0.72f)
                lineTo(w * 0.23f, h * 0.9f)
                lineTo(w * 0.47f, h * 0.75f)
                close()
            }
            drawPath(tail, tint)
        } else {
            drawLine(
                color = tint,
                start = Offset(w * 0.3f, h * 0.72f),
                end = Offset(w * 0.23f, h * 0.88f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(w * 0.23f, h * 0.88f),
                end = Offset(w * 0.43f, h * 0.75f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
        val dotRadius = w * 0.045f
        val dotY = top + height / 2f
        listOf(0.35f, 0.5f, 0.65f).forEach { x ->
            drawCircle(
                color = if (filled) Color.Transparent else tint,
                radius = dotRadius,
                center = Offset(w * x, dotY),
            )
        }
    }
}

@Composable
fun BookGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
    filled: Boolean = false,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        val left = Path().apply {
            moveTo(w * 0.5f, h * 0.26f)
            quadraticTo(w * 0.34f, h * 0.17f, w * 0.14f, h * 0.24f)
            lineTo(w * 0.14f, h * 0.77f)
            quadraticTo(w * 0.34f, h * 0.7f, w * 0.5f, h * 0.81f)
            close()
        }
        val right = Path().apply {
            moveTo(w * 0.5f, h * 0.26f)
            quadraticTo(w * 0.66f, h * 0.17f, w * 0.86f, h * 0.24f)
            lineTo(w * 0.86f, h * 0.77f)
            quadraticTo(w * 0.66f, h * 0.7f, w * 0.5f, h * 0.81f)
            close()
        }
        drawPath(left, tint, style = if (filled) Fill else Stroke(width = stroke))
        drawPath(right, tint, style = if (filled) Fill else Stroke(width = stroke))
        drawLine(
            color = tint,
            start = Offset(w * 0.5f, h * 0.26f),
            end = Offset(w * 0.5f, h * 0.81f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun ChartGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val barWidth = w * 0.17f
        val radius = CornerRadius(w * 0.06f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.14f, h * 0.56f),
            size = Size(barWidth, h * 0.28f),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.415f, h * 0.38f),
            size = Size(barWidth, h * 0.46f),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.69f, h * 0.22f),
            size = Size(barWidth, h * 0.62f),
            cornerRadius = radius,
        )
    }
}

@Composable
fun TeacherGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        drawCircle(
            color = tint,
            radius = w * 0.16f,
            center = Offset(w * 0.5f, h * 0.27f),
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.19f, h * 0.54f),
            size = Size(w * 0.62f, h * 0.34f),
            cornerRadius = CornerRadius(w * 0.2f, w * 0.2f),
            style = Stroke(width = stroke),
        )
    }
}

@Composable
fun CalendarGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.16f, h * 0.22f),
            size = Size(w * 0.68f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.12f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.16f, h * 0.4f),
            end = Offset(w * 0.84f, h * 0.4f),
            strokeWidth = stroke,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.34f, h * 0.12f),
            end = Offset(w * 0.34f, h * 0.3f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.66f, h * 0.12f),
            end = Offset(w * 0.66f, h * 0.3f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawCircle(tint, radius = w * 0.035f, center = Offset(w * 0.36f, h * 0.58f))
        drawCircle(tint, radius = w * 0.035f, center = Offset(w * 0.5f, h * 0.58f))
        drawCircle(tint, radius = w * 0.035f, center = Offset(w * 0.64f, h * 0.58f))
    }
}

@Composable
fun ExamGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.2f, h * 0.16f),
            size = Size(w * 0.6f, h * 0.74f),
            cornerRadius = CornerRadius(w * 0.1f),
            style = Stroke(width = stroke),
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.37f, h * 0.1f),
            size = Size(w * 0.26f, h * 0.13f),
            cornerRadius = CornerRadius(w * 0.05f),
            style = Stroke(width = stroke),
        )
        val check = Path().apply {
            moveTo(w * 0.34f, h * 0.55f)
            lineTo(w * 0.45f, h * 0.66f)
            lineTo(w * 0.67f, h * 0.44f)
        }
        drawPath(check, tint, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
}

@Composable
fun RepeatGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.08f
        drawArc(
            color = tint,
            startAngle = 205f,
            sweepAngle = 125f,
            useCenter = false,
            topLeft = Offset(w * 0.17f, h * 0.17f),
            size = Size(w * 0.62f, h * 0.62f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            color = tint,
            startAngle = 25f,
            sweepAngle = 125f,
            useCenter = false,
            topLeft = Offset(w * 0.21f, h * 0.21f),
            size = Size(w * 0.62f, h * 0.62f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.72f, h * 0.18f),
            end = Offset(w * 0.84f, h * 0.18f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.84f, h * 0.18f),
            end = Offset(w * 0.84f, h * 0.3f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.28f, h * 0.82f),
            end = Offset(w * 0.16f, h * 0.82f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.16f, h * 0.82f),
            end = Offset(w * 0.16f, h * 0.7f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun BellGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        val bell = Path().apply {
            moveTo(w * 0.24f, h * 0.7f)
            quadraticTo(w * 0.3f, h * 0.58f, w * 0.3f, h * 0.44f)
            quadraticTo(w * 0.3f, h * 0.2f, w * 0.5f, h * 0.2f)
            quadraticTo(w * 0.7f, h * 0.2f, w * 0.7f, h * 0.44f)
            quadraticTo(w * 0.7f, h * 0.58f, w * 0.76f, h * 0.7f)
            close()
        }
        drawPath(bell, tint, style = Stroke(width = stroke, cap = StrokeCap.Round))
        drawLine(
            color = tint,
            start = Offset(w * 0.2f, h * 0.73f),
            end = Offset(w * 0.8f, h * 0.73f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.43f, h * 0.7f),
            size = Size(w * 0.14f, h * 0.12f),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun SearchGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(20.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f
        drawCircle(
            color = tint,
            radius = w * 0.29f,
            center = Offset(w * 0.43f, h * 0.42f),
            style = Stroke(width = stroke),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.64f, h * 0.64f),
            end = Offset(w * 0.86f, h * 0.86f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun ArrowRightGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.1f
        drawLine(
            color = tint,
            start = Offset(w * 0.2f, h * 0.5f),
            end = Offset(w * 0.8f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.56f, h * 0.26f),
            end = Offset(w * 0.8f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.56f, h * 0.74f),
            end = Offset(w * 0.8f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun BackGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.1f
        drawLine(
            color = tint,
            start = Offset(w * 0.8f, h * 0.5f),
            end = Offset(w * 0.2f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.44f, h * 0.26f),
            end = Offset(w * 0.2f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.44f, h * 0.74f),
            end = Offset(w * 0.2f, h * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun PlayGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(16.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.3f, h * 0.18f)
            lineTo(w * 0.82f, h * 0.5f)
            lineTo(w * 0.3f, h * 0.82f)
            close()
        }
        drawPath(path, tint)
    }
}

@Composable
fun PauseGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val barWidth = w * 0.22f
        val radius = CornerRadius(w * 0.08f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.24f, h * 0.18f),
            size = Size(barWidth, h * 0.64f),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.54f, h * 0.18f),
            size = Size(barWidth, h * 0.64f),
            cornerRadius = radius,
        )
    }
}

@Composable
fun SkipBackGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.75f, h * 0.2f)
            lineTo(w * 0.28f, h * 0.5f)
            lineTo(w * 0.75f, h * 0.8f)
            close()
        }
        drawPath(path, tint)
        drawLine(
            color = tint,
            start = Offset(w * 0.2f, h * 0.2f),
            end = Offset(w * 0.2f, h * 0.8f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun SkipForwardGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.25f, h * 0.2f)
            lineTo(w * 0.72f, h * 0.5f)
            lineTo(w * 0.25f, h * 0.8f)
            close()
        }
        drawPath(path, tint)
        drawLine(
            color = tint,
            start = Offset(w * 0.8f, h * 0.2f),
            end = Offset(w * 0.8f, h * 0.8f),
            strokeWidth = w * 0.08f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun TargetGlyph(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.075f
        drawCircle(
            color = tint,
            radius = w * 0.36f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = tint,
            radius = w * 0.2f,
            center = Offset(w * 0.5f, h * 0.5f),
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = tint,
            radius = w * 0.055f,
            center = Offset(w * 0.5f, h * 0.5f),
        )
    }
}

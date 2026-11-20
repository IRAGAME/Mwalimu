package bi.mwalimu.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestDeep
import bi.mwalimu.app.ui.theme.Sun
import bi.mwalimu.app.ui.theme.White

private val Skin = Color(0xFF9A6545)
private val SkinShade = Color(0xFF825239)
private val Hair = Color(0xFF251A14)
private val Shirt = Color(0xFFF4B942)
private val ShirtShade = Color(0xFFE0A52F)

/**
 * Avatar dessiné localement : aucune image externe, aucun téléchargement.
 * Il sert de visage au mode cours vocal.
 */
@Composable
fun MwalimuAvatar(
    size: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1B6A47), Forest, ForestDeep),
                )
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            drawCircle(
                color = White.copy(alpha = 0.14f),
                radius = w * 0.47f,
                style = Stroke(width = w * 0.008f),
            )

            // Épaules et haut du buste.
            drawRoundRect(
                color = Shirt,
                topLeft = Offset(w * 0.12f, h * 0.69f),
                size = Size(w * 0.76f, h * 0.38f),
                cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
            )
            drawRoundRect(
                color = ShirtShade,
                topLeft = Offset(w * 0.12f, h * 0.91f),
                size = Size(w * 0.76f, h * 0.16f),
                cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
            )

            // Cou et col.
            drawRoundRect(
                color = SkinShade,
                topLeft = Offset(w * 0.43f, h * 0.57f),
                size = Size(w * 0.14f, h * 0.16f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            )
            drawRoundRect(
                color = Cream,
                topLeft = Offset(w * 0.42f, h * 0.69f),
                size = Size(w * 0.16f, h * 0.09f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            )

            // Cheveux, oreilles et visage.
            drawOval(
                color = Hair,
                topLeft = Offset(w * 0.235f, h * 0.09f),
                size = Size(w * 0.53f, h * 0.56f),
            )
            drawCircle(
                color = SkinShade,
                radius = w * 0.052f,
                center = Offset(w * 0.285f, h * 0.47f),
            )
            drawCircle(
                color = SkinShade,
                radius = w * 0.052f,
                center = Offset(w * 0.715f, h * 0.47f),
            )
            drawOval(
                color = Skin,
                topLeft = Offset(w * 0.30f, h * 0.205f),
                size = Size(w * 0.40f, h * 0.455f),
            )

            // Front et mèches.
            drawArc(
                color = Hair,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(w * 0.30f, h * 0.15f),
                size = Size(w * 0.40f, h * 0.27f),
            )
            drawCircle(
                color = Hair,
                radius = w * 0.075f,
                center = Offset(w * 0.33f, h * 0.28f),
            )
            drawCircle(
                color = Hair,
                radius = w * 0.062f,
                center = Offset(w * 0.67f, h * 0.28f),
            )

            // Sourcils.
            drawLine(
                color = Hair,
                start = Offset(w * 0.365f, h * 0.35f),
                end = Offset(w * 0.455f, h * 0.338f),
                strokeWidth = w * 0.017f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Hair,
                start = Offset(w * 0.545f, h * 0.338f),
                end = Offset(w * 0.635f, h * 0.35f),
                strokeWidth = w * 0.017f,
                cap = StrokeCap.Round,
            )

            // Yeux.
            drawCircle(color = Cream, radius = w * 0.034f, center = Offset(w * 0.415f, h * 0.425f))
            drawCircle(color = Cream, radius = w * 0.034f, center = Offset(w * 0.585f, h * 0.425f))
            drawCircle(color = Hair, radius = w * 0.017f, center = Offset(w * 0.42f, h * 0.43f))
            drawCircle(color = Hair, radius = w * 0.017f, center = Offset(w * 0.58f, h * 0.43f))
            drawCircle(color = White, radius = w * 0.005f, center = Offset(w * 0.426f, h * 0.424f))
            drawCircle(color = White, radius = w * 0.005f, center = Offset(w * 0.586f, h * 0.424f))

            // Lunettes.
            val frame = Stroke(width = w * 0.012f, cap = StrokeCap.Round)
            drawRoundRect(
                color = Cream.copy(alpha = 0.92f),
                topLeft = Offset(w * 0.352f, h * 0.385f),
                size = Size(w * 0.13f, h * 0.09f),
                cornerRadius = CornerRadius(w * 0.035f, w * 0.035f),
                style = frame,
            )
            drawRoundRect(
                color = Cream.copy(alpha = 0.92f),
                topLeft = Offset(w * 0.518f, h * 0.385f),
                size = Size(w * 0.13f, h * 0.09f),
                cornerRadius = CornerRadius(w * 0.035f, w * 0.035f),
                style = frame,
            )
            drawLine(
                color = Cream.copy(alpha = 0.92f),
                start = Offset(w * 0.482f, h * 0.425f),
                end = Offset(w * 0.518f, h * 0.425f),
                strokeWidth = w * 0.012f,
                cap = StrokeCap.Round,
            )

            // Nez et sourire.
            drawLine(
                color = SkinShade,
                start = Offset(w * 0.50f, h * 0.475f),
                end = Offset(w * 0.48f, h * 0.525f),
                strokeWidth = w * 0.012f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = SkinShade,
                start = Offset(w * 0.48f, h * 0.525f),
                end = Offset(w * 0.515f, h * 0.525f),
                strokeWidth = w * 0.012f,
                cap = StrokeCap.Round,
            )
            drawArc(
                color = Hair,
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.435f, h * 0.505f),
                size = Size(w * 0.13f, h * 0.075f),
                style = Stroke(width = w * 0.016f, cap = StrokeCap.Round),
            )

            // Un peu de couleur sur les joues.
            drawCircle(
                color = Color(0xFFC96F4A).copy(alpha = 0.24f),
                radius = w * 0.035f,
                center = Offset(w * 0.35f, h * 0.53f),
            )
            drawCircle(
                color = Color(0xFFC96F4A).copy(alpha = 0.24f),
                radius = w * 0.035f,
                center = Offset(w * 0.65f, h * 0.53f),
            )

            // Petit bijou d'oreille.
            drawCircle(color = Sun, radius = w * 0.012f, center = Offset(w * 0.287f, h * 0.545f))
        }
    }
}

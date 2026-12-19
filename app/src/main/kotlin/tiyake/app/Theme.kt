package tiyake.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import tiyake.core.Category

/** The look: a game-show stage. Deep ultramarine, soft spotlights, one gold for what matters. */
object T {
    val bgTop = Color(0xFF0D0A3A)
    val bgBottom = Color(0xFF241A9E)
    val ink = Color(0xFFF7F4FF)
    val dim = Color(0xFFBDB6F5)
    val gold = Color(0xFFFFC83D)
    val mint = Color(0xFF2EE6A6)
    val coral = Color(0xFFFF5470)
    val onGold = Color(0xFF1B1140)
    val glass = Color(0x1FFFFFFF)
    val glassStrong = Color(0x33FFFFFF)

    fun category(c: Category): Color = when (c) {
        Category.TRK -> Color(0xFFFF5470)
        Category.MOV -> Color(0xFFFF9F5C)
        Category.MUS -> Color(0xFFE879F9)
        Category.LIT -> Color(0xFF7DD3FC)
        Category.FOD -> Color(0xFFFACC15)
        Category.ETH -> Color(0xFF35D07F)
        Category.AFR -> Color(0xFFFFA94D)
        Category.WLD -> Color(0xFF4DB8FF)
        Category.HIS -> Color(0xFFD9B36A)
        Category.SCI -> Color(0xFFB58CFF)
        Category.NAT -> Color(0xFF19D3C5)
        Category.SPO -> Color(0xFFA3E635)
        Category.CUL -> Color(0xFFFF7AC8)
        Category.TEC -> Color(0xFF8FA3FF)
        Category.NUM -> Color(0xFFFFD24A)
        Category.FLG -> Color(0xFFFF7A45)
    }
}

/** The backdrop every screen sits on. [sway] moves the two spotlights slowly. */
@Composable
fun Stage(sway: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val t = rememberInfiniteTransition(label = "beams")
    val shift by t.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "shift",
    )
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(T.bgTop, T.bgBottom)))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val dx = if (sway) shift * w * 0.04f else 0f
            val a = Path().apply {
                moveTo(w * 0.18f + dx, 0f)
                lineTo(-w * 0.15f + dx, h * 0.75f)
                lineTo(w * 0.55f + dx, h * 0.75f)
                close()
            }
            val b = Path().apply {
                moveTo(w * 0.86f - dx, 0f)
                lineTo(w * 0.45f - dx, h * 0.7f)
                lineTo(w * 1.2f - dx, h * 0.7f)
                close()
            }
            drawPath(a, Brush.verticalGradient(listOf(Color(0x24FFFFFF), Color.Transparent), 0f, h * 0.75f))
            drawPath(b, Brush.verticalGradient(listOf(Color(0x1AFFFFFF), Color.Transparent), 0f, h * 0.7f))
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars), content = content)
    }
}

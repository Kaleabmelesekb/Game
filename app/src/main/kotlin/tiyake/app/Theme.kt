package tiyake.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The look: minimal and dark. Near-black, hairline borders, mono labels, white for the main action. */
object T {
    val bg = Color(0xFF0A0A0B)
    val surface = Color(0xFF141416)
    val hover = Color(0xFF1C1C1F)
    val border = Color(0xFF262629)
    val borderStrong = Color(0xFF3F3F46)
    val ink = Color(0xFFF4F4F5)
    val muted = Color(0xFF8E8E93)
    val dim = Color(0xFF52525B)
    val sage = Color(0xFF4ADE80)
    val crimson = Color(0xFFF87171)
}

val Mono: FontFamily = FontFamily.Monospace

private val Round12 = RoundedCornerShape(12.dp)

/** Card with a 1dp hairline border. */
fun Modifier.card(shape: Shape = RoundedCornerShape(14.dp), fill: Color = T.surface, line: Color = T.border): Modifier =
    this.clip(shape).background(fill).border(1.dp, line, shape)

/** Small uppercase mono caption. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = T.muted, size: Int = 11) {
    Text(
        text.uppercase(),
        color = color,
        fontSize = size.sp,
        fontFamily = Mono,
        letterSpacing = 1.sp,
        modifier = modifier,
    )
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(Round12)
            .background(T.ink)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = T.bg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp)
    }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .card(Round12)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = T.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/** A 1dp line. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(T.border))
}

/** The backdrop every screen sits on. */
@Composable
fun Stage(sway: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(T.bg)) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars), content = content)
    }
}

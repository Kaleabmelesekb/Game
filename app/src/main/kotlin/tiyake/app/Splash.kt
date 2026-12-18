package tiyake.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The flash screen: the word lands, the question mark pops, a light sweeps across. */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val word = remember { Animatable(0f) }
    val mark = remember { Animatable(0f) }
    val sweep = remember { Animatable(0f) }
    val tag = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { word.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
        delay(380)
        launch { mark.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium)) }
        delay(260)
        launch { sweep.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
        launch { tag.animateTo(1f, tween(500)) }
        delay(1250)
        onDone()
    }

    Stage(sway = false) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "tiyake",
                    color = T.ink,
                    fontSize = 68.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2).sp,
                    modifier = Modifier
                        .alpha(word.value)
                        .graphicsLayer { translationY = (1f - word.value) * 40f },
                )
                Text(
                    "?",
                    color = T.gold,
                    fontSize = 68.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.scale(mark.value).alpha(mark.value),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Ethiopian trivia that never runs out",
                color = T.dim,
                fontSize = 16.sp,
                modifier = Modifier.alpha(tag.value),
            )
        }
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val x = -w * 0.5f + sweep.value * w * 2f
            drawRect(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0x22FFFFFF), Color.Transparent),
                    startX = x - w * 0.25f,
                    endX = x + w * 0.25f,
                ),
                size = androidx.compose.ui.geometry.Size(w, h),
            )
        }
    }
}

package tiyake.app

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tiyake.core.Mode
import tiyake.core.Summary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ResultScreen(summary: Summary, newBest: Boolean, onAgain: () -> Unit, onHome: () -> Unit) {
    val ctx = LocalContext.current
    var target by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { target = summary.score }
    val shown by animateIntAsState(target, tween(1100, easing = FastOutSlowInEasing), label = "final")
    val daily = summary.mode == Mode.DAILY
    val pct = if (summary.asked == 0) 0 else summary.correct * 100 / summary.asked

    Stage {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp)) {
            Spacer(Modifier.height(28.dp))
            Label(if (daily) "Daily 10 complete" else "Session complete")
            Spacer(Modifier.height(8.dp))
            Text(
                if (daily) "Mixed topics" else (summary.category?.title ?: "Mixed topics"),
                color = T.muted,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    formatScore(shown),
                    color = T.ink,
                    fontSize = 56.sp,
                    fontFamily = Mono,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-2).sp,
                    lineHeight = 56.sp,
                )
                Spacer(Modifier.width(10.dp))
                Text("pts", color = T.muted, fontSize = 14.sp, fontFamily = Mono, modifier = Modifier.padding(bottom = 6.dp))
            }
            if (newBest) {
                Spacer(Modifier.height(12.dp))
                Label(
                    "New best",
                    color = T.sage,
                    modifier = Modifier
                        .border(1.dp, T.sage.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    size = 10,
                )
            }
            Spacer(Modifier.height(28.dp))
            Hairline()
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
                Stat(if (daily) "${summary.correct}/${summary.asked}" else summary.asked.toString(), if (daily) "Right" else "Answered", Modifier.weight(1f), false)
                Stat("$pct%", "Accuracy", Modifier.weight(1f), true)
                Stat(summary.bestStreak.toString(), "Best streak", Modifier.weight(1f), true)
            }
            Hairline()
            Spacer(Modifier.height(8.dp))
            DetailRow("Correct", summary.correct.toString(), T.sage)
            DetailRow("Incorrect", (summary.asked - summary.correct).coerceAtLeast(0).toString(), T.crimson)
            if (daily && summary.history.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(grid(summary), fontSize = 22.sp, lineHeight = 30.sp)
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("Share", Modifier.weight(1f)) { share(ctx, summary) }
                GhostButton("Home", Modifier.weight(1f), onHome)
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton(if (daily) "Replay for fun" else "Play again", Modifier.fillMaxWidth(), onAgain)
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier, divider: Boolean) {
    Row(modifier) {
        if (divider) Box(Modifier.width(1.dp).height(40.dp).background(T.border))
        Column(Modifier.padding(start = if (divider) 16.dp else 0.dp)) {
            Label(label, size = 10)
            Spacer(Modifier.height(4.dp))
            Text(value, color = T.ink, fontSize = 18.sp, fontFamily = Mono, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, color = T.muted, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Text(value, color = color, fontSize = 13.sp, fontFamily = Mono)
    }
}

private fun grid(s: Summary): String = s.history.joinToString("") { if (it) "\uD83D\uDFE9" else "\uD83D\uDFE5" }

private fun share(ctx: Context, s: Summary) {
    val text = if (s.mode == Mode.DAILY) {
        val day = SimpleDateFormat("d MMM", Locale.US).format(Date())
        "Tiyake daily $day\n" + grid(s) + "\n" + s.correct + "/" + s.asked + ", " + formatScore(s.score) + " points. Can you beat it?"
    } else {
        "I scored " + formatScore(s.score) + " on Tiyake: " + s.correct + " right, best streak " + s.bestStreak + ". Can you beat it?"
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    ctx.startActivity(Intent.createChooser(send, "Share your score"))
}

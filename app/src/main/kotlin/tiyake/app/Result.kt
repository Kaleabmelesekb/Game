package tiyake.app

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
    val shown by animateIntAsState(target, tween(1300, easing = FastOutSlowInEasing), label = "final")
    val daily = summary.mode == Mode.DAILY
    val pct = if (summary.asked == 0) 0 else summary.correct * 100 / summary.asked

    Stage {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.7f))
            Text(
                if (daily) "Daily 10 done" else "Run over",
                color = T.dim,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(formatScore(shown), color = T.gold, fontSize = 84.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
            Text("points", color = T.dim, fontSize = 16.sp)
            if (newBest) {
                Spacer(Modifier.height(14.dp))
                Text(
                    "New best",
                    color = T.onGold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .rotate(-4f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(T.gold)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            Spacer(Modifier.height(28.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat(if (daily) "${summary.correct} of ${summary.asked}" else summary.asked.toString(), if (daily) "right" else "answered")
                Stat("$pct%", "accuracy")
                Stat(summary.bestStreak.toString(), "best streak")
            }
            if (daily && summary.history.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(grid(summary), fontSize = 26.sp, textAlign = TextAlign.Center, lineHeight = 34.sp)
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(T.gold)
                    .clickable(onClick = onAgain)
                    .padding(vertical = 17.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (daily) "Replay for fun" else "Play again", color = T.onGold, fontSize = 19.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(T.glass)
                        .clickable { share(ctx, summary) }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Share", color = T.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(T.glass)
                        .clickable(onClick = onHome)
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Home", color = T.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = T.ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
        Text(label, color = T.dim, fontSize = 13.sp)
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

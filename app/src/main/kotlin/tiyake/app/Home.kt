package tiyake.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tiyake.core.Bank
import tiyake.core.Category

@Composable
fun Wordmark(size: Int) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("tiyake", color = T.ink, fontSize = size.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
        Text("?", color = T.gold, fontSize = size.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun HomeScreen(
    store: Store,
    bank: Bank,
    version: Int,
    onPlay: (Category?) -> Unit,
    onDaily: () -> Unit,
) {
    // `version` changes after every run so the numbers below are read again.
    val best = store.best + version * 0
    val streak = store.liveStreak()
    val done = store.dailyDone()
    val cats = Category.entries

    Stage {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Wordmark(30)
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatScore(best), color = T.gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("your best", color = T.dim, fontSize = 12.sp)
                    }
                }
            }
            item {
                Text(
                    "Selam. How far can you get?",
                    color = T.ink,
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            item { PlayHero(onClick = { onPlay(null) }) }
            item { DailyTile(done, store.dailyRight, store.dailyScore, streak, onDaily) }
            item {
                Text(
                    "Pick a topic",
                    color = T.ink,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(cats.chunked(2)) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (c in pair) {
                        TopicTile(c, Modifier.weight(1f)) { onPlay(c) }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item {
                Text(
                    "${bank.rows.size} written questions, plus endless flags, capitals, elements and sums. Each run mixes them differently.",
                    color = T.dim,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayHero(onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(T.gold, T.gold)))
            .clickable(onClick = onClick),
    ) {
        Text(
            "?",
            color = T.onGold.copy(alpha = 0.12f),
            fontSize = 190.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 20.dp).rotate(12f),
        )
        Column(Modifier.align(Alignment.CenterStart).padding(start = 24.dp)) {
            Text("Play", color = T.onGold, fontSize = 48.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
            Text("Endless. Three lives. Every topic.", color = T.onGold, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun DailyTile(done: Boolean, right: Int, score: Int, streak: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(T.glass)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Daily 10", color = T.ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(2.dp))
            Text(
                if (done) "Today: $right of 10, ${formatScore(score)} points. Tap to replay." else "Ten questions, same for everyone today.",
                color = T.dim,
                fontSize = 14.sp,
                lineHeight = 19.sp,
            )
        }
        Spacer(Modifier.width(14.dp))
        Box(
            Modifier.size(58.dp).clip(CircleShape).background(if (streak > 0) T.gold else T.glassStrong),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(streak.toString(), color = if (streak > 0) T.onGold else T.ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
                Text("days", color = if (streak > 0) T.onGold else T.dim, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun TopicTile(c: Category, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .height(88.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(T.glass)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.width(6.dp).fillMaxHeight().background(T.category(c)))
        Column(Modifier.padding(start = 14.dp, end = 10.dp).align(Alignment.CenterVertically)) {
            Text(c.title, color = T.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(c.blurb, color = T.dim, fontSize = 12.sp, lineHeight = 16.sp, fontFamily = FontFamily.Default)
        }
    }
}

fun formatScore(n: Int): String = String.format(java.util.Locale.US, "%,d", n)

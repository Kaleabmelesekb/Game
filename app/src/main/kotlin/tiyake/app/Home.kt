package tiyake.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tiyake.core.Bank
import tiyake.core.Category
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun Wordmark(size: Int) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text("Tiyake", color = T.ink, fontSize = size.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp)
        Text("?", color = T.dim, fontSize = size.sp, fontWeight = FontWeight.SemiBold)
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
    val today = SimpleDateFormat("MMM d", Locale.US).format(Date())

    Stage {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(32.dp).card(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text("T", color = T.ink, fontSize = 12.sp, fontFamily = Mono, fontWeight = FontWeight.SemiBold) }
                    Spacer(Modifier.width(10.dp))
                    Wordmark(16)
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.card(RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (streak > 0) T.sage else T.dim))
                        Spacer(Modifier.width(6.dp))
                        Text("${streak}d", color = T.ink, fontSize = 11.sp, fontFamily = Mono)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("${formatScore(best)} PTS", color = T.muted, fontSize = 11.sp, fontFamily = Mono)
                }
            }
            item { DailyCard(today, done, store.dailyRight, store.dailyScore, onDaily) }
            item { EndlessCard(onClick = { onPlay(null) }) }
            item {
                Column {
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Label("Categories")
                        Spacer(Modifier.weight(1f))
                        Label("${cats.size} topics", color = T.dim)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (pair in cats.chunked(2)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                for (c in pair) {
                                    TopicTile(c, bank, Modifier.weight(1f)) { onPlay(c) }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "${bank.rows.size} written questions, plus endless flags, capitals, elements and sums.",
                    color = T.dim,
                    fontSize = 11.sp,
                    fontFamily = Mono,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun DailyCard(date: String, done: Boolean, right: Int, score: Int, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().card(RoundedCornerShape(14.dp)).padding(20.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Label("Daily challenge")
            Spacer(Modifier.weight(1f))
            Label("$date · 10 Q")
        }
        Spacer(Modifier.height(12.dp))
        Text("Daily 10", color = T.ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "Ten questions across every topic. Same set for everyone today.",
            color = T.muted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(20.dp))
        Hairline()
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth()) {
                    Label("Today", size = 10)
                    Spacer(Modifier.weight(1f))
                    Text(if (done) "$right/10" else "0/10", color = T.ink, fontSize = 10.sp, fontFamily = Mono)
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(2.dp).background(T.border)) {
                    Box(Modifier.fillMaxWidth(if (done) right / 10f else 0f).height(2.dp).background(T.ink))
                }
                if (done) {
                    Spacer(Modifier.height(6.dp))
                    Text("${formatScore(score)} points", color = T.dim, fontSize = 10.sp, fontFamily = Mono)
                }
            }
            Spacer(Modifier.width(16.dp))
            PrimaryButton(if (done) "Replay" else "Play", onClick = onClick)
        }
    }
}

@Composable
private fun EndlessCard(onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().card(RoundedCornerShape(14.dp)).padding(20.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Label("Endless run")
            Spacer(Modifier.weight(1f))
            Label("3 lives")
        }
        Spacer(Modifier.height(12.dp))
        Text("Survival", color = T.ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.4).sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "Every topic, mixed. Questions get harder and the clock gets shorter.",
            color = T.muted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            PrimaryButton("Play", onClick = onClick)
        }
    }
}

@Composable
private fun TopicTile(c: Category, bank: Bank, modifier: Modifier, onClick: () -> Unit) {
    val generated = c == Category.NUM || c == Category.FLG
    Column(
        modifier
            .height(112.dp)
            .card(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth()) {
            Label(c.code, color = T.dim, size = 10)
            Spacer(Modifier.weight(1f))
            Text(if (generated) "∞" else bank.count(c).toString(), color = T.dim, fontSize = 11.sp, fontFamily = Mono)
        }
        Column {
            Text(c.title, color = T.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp)
            Spacer(Modifier.height(3.dp))
            Text(c.blurb, color = T.muted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2)
        }
    }
}

fun formatScore(n: Int): String = String.format(Locale.US, "%,d", n)

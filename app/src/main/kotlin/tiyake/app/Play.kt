package tiyake.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import tiyake.core.Category
import tiyake.core.Mode
import tiyake.core.Session
import tiyake.core.Summary
import java.util.Locale

private enum class Phase { ASKING, REVEAL }

@Composable
fun PlayScreen(session: Session, onFinish: (Summary) -> Unit) {
    var q by remember { mutableStateOf(session.next()) }
    var phase by remember { mutableStateOf(Phase.ASKING) }
    var picked by remember { mutableIntStateOf(-1) }
    var removed by remember { mutableStateOf(emptySet<Int>()) }
    var limit by remember { mutableFloatStateOf(session.timeLimit()) }
    var timeLeft by remember { mutableFloatStateOf(session.timeLimit()) }
    var lives by remember { mutableIntStateOf(session.lives) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var fifty by remember { mutableIntStateOf(session.fifty) }
    var skips by remember { mutableIntStateOf(session.skips) }
    var number by remember { mutableIntStateOf(1) }
    var lastRight by remember { mutableStateOf(false) }
    var lastPoints by remember { mutableIntStateOf(0) }
    var lastBonus by remember { mutableStateOf(false) }

    fun sync() {
        lives = session.lives
        score = session.score
        streak = session.streak
        fifty = session.fifty
        skips = session.skips
    }

    fun submit(choice: Int) {
        if (phase != Phase.ASKING) return
        val out = session.answer(choice, timeLeft)
        picked = choice
        lastRight = out.correct
        lastPoints = out.points
        lastBonus = out.bonusLife
        phase = Phase.REVEAL
        sync()
    }

    fun show(next: tiyake.core.Question) {
        q = next
        picked = -1
        removed = emptySet()
        limit = session.timeLimit()
        timeLeft = limit
        number = session.asked + 1
        phase = Phase.ASKING
    }

    fun advance() {
        if (session.isOver) onFinish(session.summary()) else show(session.next())
    }

    fun skip() {
        if (phase == Phase.ASKING && session.skip()) {
            sync()
            show(session.next())
        }
    }

    fun halve() {
        if (phase != Phase.ASKING) return
        val gone = session.useFifty()
        if (gone.isNotEmpty()) {
            removed = gone
            sync()
        }
    }

    BackHandler { onFinish(session.summary()) }

    LaunchedEffect(q, phase) {
        if (phase == Phase.ASKING) {
            var last = withFrameNanosCompat()
            while (timeLeft > 0f) {
                val now = withFrameNanosCompat()
                timeLeft = (timeLeft - (now - last) / 1e9f).coerceAtLeast(0f)
                last = now
            }
            submit(-1)
        } else {
            delay(if (q.note.isNotBlank()) 2800L else 1300L)
            advance()
        }
    }

    val shownScore by animateIntAsState(score, tween(450), label = "score")
    val secs = kotlin.math.ceil(timeLeft.toDouble()).toInt()
    val low = timeLeft <= 5f

    Stage(sway = false) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "←",
                    color = T.muted,
                    fontSize = 22.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onFinish(session.summary()) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (session.mode == Mode.SURVIVAL) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            val slots = maxOf(3, lives)
                            for (i in 0 until slots) {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .then(if (i < lives) Modifier.background(T.ink) else Modifier.border(1.dp, T.borderStrong, CircleShape)),
                                )
                            }
                        }
                    } else {
                        val n = minOf(number, Session.DAILY_COUNT)
                        Text(
                            String.format(Locale.US, "%02d / %02d", n, Session.DAILY_COUNT),
                            color = T.ink,
                            fontSize = 12.sp,
                            fontFamily = Mono,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp,
                        )
                    }
                }
                Text(
                    "${secs}s",
                    color = if (low && phase == Phase.ASKING) T.crimson else T.muted,
                    fontSize = 12.sp,
                    fontFamily = Mono,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(40.dp),
                )
            }

            Spacer(Modifier.height(10.dp))
            TimerBar((timeLeft / limit).coerceIn(0f, 1f), phase == Phase.ASKING, low)
            Spacer(Modifier.height(24.dp))

            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Label(q.category.title)
                    Spacer(Modifier.weight(1f))
                    Text(
                        formatScore(shownScore) + if (streak >= 2) String.format(Locale.US, "  ×%.1f", session.multiplier()) else "",
                        color = T.muted,
                        fontSize = 11.sp,
                        fontFamily = Mono,
                        letterSpacing = 0.5.sp,
                    )
                }
                Spacer(Modifier.height(12.dp))
                QuestionText(q.category, q.text)
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(64.dp)) {
                    if (phase == Phase.REVEAL) {
                        Column {
                            if (lastRight) {
                                Text(
                                    "+" + formatScore(lastPoints) + if (lastBonus) "   +1 life" else "",
                                    color = T.sage,
                                    fontSize = 14.sp,
                                    fontFamily = Mono,
                                    fontWeight = FontWeight.Medium,
                                )
                            } else {
                                Text(
                                    (if (picked < 0) "Time is up. " else "Not quite. ") + "It is " + q.correctText,
                                    color = T.crimson,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (q.note.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(q.note, color = T.muted, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            val bigOptions = q.category == Category.FLG && q.text.startsWith("Which of these")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in q.options.indices) {
                    AnswerTile(
                        letter = "ABCD"[i].toString(),
                        text = q.options[i],
                        big = bigOptions,
                        state = when {
                            phase == Phase.REVEAL && i == q.answer -> TileState.RIGHT
                            phase == Phase.REVEAL && i == picked -> TileState.WRONG
                            phase == Phase.REVEAL -> TileState.DIM
                            i in removed -> TileState.GONE
                            else -> TileState.OPEN
                        },
                        onClick = { submit(i) },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Hairline()
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Lifeline("50/50", fifty, phase == Phase.ASKING && fifty > 0, Modifier.weight(1f)) { halve() }
                if (session.mode == Mode.SURVIVAL) {
                    Lifeline("Skip", skips, phase == Phase.ASKING && skips > 0, Modifier.weight(1f)) { skip() }
                }
            }
        }
    }
}

/** Waits for the next frame so the timer follows the screen and pauses when the app is hidden. */
private suspend fun withFrameNanosCompat(): Long = androidx.compose.runtime.withFrameNanos { it }

@Composable
private fun QuestionText(cat: Category, text: String) {
    val parts = if (cat == Category.FLG && text.contains("  ")) text.split("  ", limit = 2) else null
    if (parts != null) {
        Text(
            parts[0],
            color = T.ink,
            fontSize = 20.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.4).sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(parts[1].trim(), fontSize = 84.sp, lineHeight = 96.sp)
    } else {
        Text(
            text,
            color = T.ink,
            fontSize = 20.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.4).sp,
        )
    }
}

@Composable
private fun TimerBar(fraction: Float, running: Boolean, low: Boolean) {
    Box(Modifier.fillMaxWidth().height(2.dp).background(T.border)) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(2.dp)
                .background(if (!running) T.dim else if (low) T.crimson else T.ink),
        )
    }
}

private enum class TileState { OPEN, RIGHT, WRONG, DIM, GONE }

@Composable
private fun AnswerTile(letter: String, text: String, big: Boolean, state: TileState, onClick: () -> Unit) {
    val accent = when (state) {
        TileState.RIGHT -> T.sage
        TileState.WRONG -> T.crimson
        else -> null
    }
    val bg by animateColorAsState(accent?.copy(alpha = 0.10f) ?: T.surface, tween(160), label = "tile")
    val line by animateColorAsState(accent?.copy(alpha = 0.50f) ?: T.border, tween(160), label = "line")
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (state == TileState.GONE) 0.2f else if (state == TileState.DIM) 0.5f else 1f)
            .card(RoundedCornerShape(12.dp), bg, line)
            .clickable(enabled = state == TileState.OPEN, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (big) 8.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(letter, color = accent ?: T.muted, fontSize = 11.sp, fontFamily = Mono, modifier = Modifier.width(24.dp))
        if (big) {
            Text(text, fontSize = 40.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        } else {
            Text(
                text,
                color = T.ink,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                modifier = Modifier.weight(1f),
            )
        }
        if (accent != null) {
            Text(if (state == TileState.RIGHT) "✓" else "✕", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Lifeline(label: String, count: Int, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.35f)
            .card(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color(0xFFD4D4D8), fontSize = 11.sp, fontFamily = Mono)
        Spacer(Modifier.width(8.dp))
        Text(count.toString(), color = T.dim, fontSize = 10.sp, fontFamily = Mono)
    }
}

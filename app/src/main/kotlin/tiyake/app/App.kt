package tiyake.app

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import tiyake.core.Bank
import tiyake.core.Category
import tiyake.core.Mode
import tiyake.core.Session
import tiyake.core.Summary

sealed interface Screen {
    data object Splash : Screen
    data object Home : Screen
    class Play(val session: Session) : Screen
    class Result(val summary: Summary, val newBest: Boolean) : Screen
}

@Composable
fun TiyakeApp(bank: Bank, store: Store) {
    var screen by remember { mutableStateOf<Screen>(Screen.Splash) }
    var homeVersion by remember { mutableStateOf(0) }

    fun survival(cat: Category?) {
        screen = Screen.Play(Session(Mode.SURVIVAL, cat, bank, System.nanoTime(), store.seen))
    }

    fun daily() {
        screen = Screen.Play(Session(Mode.DAILY, null, bank, store.today() * 7919L))
    }

    Crossfade(targetState = screen, animationSpec = tween(280), label = "screen") { s ->
        when (s) {
            Screen.Splash -> SplashScreen { screen = Screen.Home }
            Screen.Home -> HomeScreen(store, bank, homeVersion, ::survival, ::daily)
            is Screen.Play -> PlayScreen(s.session) { summary ->
                val best = store.record(summary)
                homeVersion++
                screen = Screen.Result(summary, best)
            }
            is Screen.Result -> ResultScreen(
                summary = s.summary,
                newBest = s.newBest,
                onAgain = {
                    if (s.summary.mode == Mode.DAILY) daily() else survival(s.summary.category)
                },
                onHome = { screen = Screen.Home },
            )
        }
    }
}

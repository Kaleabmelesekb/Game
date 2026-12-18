package tiyake.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import tiyake.core.Bank

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val bank = Bank.parse(assets.open("questions.txt").bufferedReader(Charsets.UTF_8).use { it.readText() })
        val store = Store(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TiyakeApp(bank, store)
            }
        }
    }
}

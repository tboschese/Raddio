package app.raddio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.raddio.ui.RaddioRoot
import app.raddio.ui.RaddioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setOnExitAnimationListener { splash -> splash.remove() }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(0xFF101112.toInt()),
            navigationBarStyle = SystemBarStyle.dark(0xFF101112.toInt()),
        )
        val graph = (application as RaddioApp).graph
        setContent {
            RaddioTheme {
                RaddioRoot(graph, showIntro = savedInstanceState == null)
            }
        }
    }
}

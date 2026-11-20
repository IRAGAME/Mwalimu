package bi.mwalimu.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import bi.mwalimu.app.ui.MwalimuRoot
import bi.mwalimu.app.ui.theme.MwalimuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val container = (application as MwalimuApp).container
        setContent {
            MwalimuTheme {
                MwalimuRoot(
                    chapters = container.chapters,
                    tutorSession = container.tutorSession,
                    voice = container.voice,
                    progress = container.progress,
                    onQuizCompleted = container::recordQuizResult,
                )
            }
        }
    }
}

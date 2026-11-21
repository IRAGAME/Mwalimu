package bi.mwalimu.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import bi.mwalimu.app.ui.MwalimuRoot
import bi.mwalimu.app.ui.onboarding.OnboardingFlow
import bi.mwalimu.app.ui.theme.MwalimuTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val container = (application as MwalimuApp).container
        setContent {
            val initialProfile = remember { container.settings.profile() }
            var onboardingCompleted by remember {
                mutableStateOf(initialProfile.onboardingCompleted)
            }
            val scope = rememberCoroutineScope()
            MwalimuTheme {
                if (!onboardingCompleted) {
                    OnboardingFlow(
                        initialProfile = initialProfile,
                        onPreviewVoice = {
                            scope.launch {
                                container.voice.speak(
                                    "Bonjour et bienvenue sur MWALIMU. Apprenons ensemble.",
                                )
                            }
                        },
                        onComplete = { draft ->
                            container.settings.saveOnboarding(
                                name = draft.name,
                                level = draft.level,
                                dailyGoalMinutes = draft.dailyGoalMinutes,
                                teacherName = draft.teacherName,
                                teacherVoice = draft.teacherVoice,
                            )
                            container.tutorSession.updateWelcomeMessage(draft.name)
                            container.voice.stopSpeaking()
                            onboardingCompleted = true
                        },
                    )
                } else {
                    MwalimuRoot(
                        chapters = container.chapters,
                        tutorSession = container.tutorSession,
                        voice = container.voice,
                        progress = container.progress,
                        onQuizCompleted = container::recordQuizResult,
                        studentName = container.settings.profile().name,
                    )
                }
            }
        }
    }
}

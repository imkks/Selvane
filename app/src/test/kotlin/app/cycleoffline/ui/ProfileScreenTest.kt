package app.cycleoffline.ui

import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import app.cycleoffline.data.AppDatabase
import app.cycleoffline.data.PinStore
import app.cycleoffline.data.Repository
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Regression test for the v0.4.2 Profile instant crash: SettingsRow's
 * trailing-lambda call sites bound to `trailing` content instead of
 * `onClick`, executing toggleRow() during composition in an infinite
 * recomposition loop. Rendering ProfileScreen at all (and expanding a
 * row) proves the handlers are click handlers again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProfileScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun renderProfile(settings: Settings = Settings(onboarded = true)) {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        compose.setContent {
            AppTheme(dark = true) {
                ProfileScreen(Repository(db), PinStore(context), settings) {}
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun profileRendersFreshInstall() {
        renderProfile()
        compose.onNodeWithText("Profile").assertExists()
        compose.onNodeWithText("Cycle length").assertExists()
    }

    @Test
    fun profileRowExpandsOnClickNotComposition() {
        renderProfile()
        compose.onNodeWithText("Cycle length").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Smart-calculate from my history (ignores irregular cycles)")
            .assertExists()
    }

    @Test
    fun profileRendersPregnancyMode() {
        renderProfile(Settings(onboarded = true, mode = Mode.PREGNANCY))
        compose.onNodeWithText("Profile").assertExists()
    }
}

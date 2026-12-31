package app.cycleoffline.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlin.math.abs
import java.time.LocalDateTime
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

    private var captured: Settings? = null

    private fun renderProfile(
        settings: Settings = Settings(onboarded = true),
        dark: Boolean = true,
        fontScale: Float = 1f,
    ) {
        captured = null
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        compose.setContent {
            // Stateful harness: settings writes round-trip like AppRoot,
            // so a saved name / flipped toggle re-renders the row.
            var current by remember { mutableStateOf(settings) }
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale),
            ) {
                AppTheme(dark = dark) {
                    ProfileScreen(Repository(db), PinStore(context), current) {
                        captured = it
                        current = it
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun profileRendersFreshInstall() {
        renderProfile()
        compose.onNodeWithText("Profile").assertExists()
        compose.onNodeWithText("Cycle & dates").assertExists()
    }

    @Test
    fun profileRowExpandsOnClickNotComposition() {
        renderProfile()
        compose.onNodeWithText("Cycle & dates").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Smart-calculate")
            .assertExists()
    }

    @Test
    fun profileNamePlaceholderAndSavePersists() {
        renderProfile()
        // No hardcoded initial / "Your name" placeholder row.
        compose.onNodeWithText("Add your name").assertExists()
        compose.onNodeWithText("28d cycle · 5d period").assertExists()
        compose.onNodeWithText("Add your name").performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput("Asha")
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()
        assertEquals("Asha", captured?.userName)
        compose.onNodeWithText("Asha").assertExists()
    }

    @Test
    fun profileThemeSelectorPinsLight() {
        renderProfile(Settings(onboarded = true, themeMode = ThemeMode.DARK))
        compose.onNodeWithText("Light")
            .performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(ThemeMode.LIGHT, captured?.themeMode)
    }

    @Test
    fun profileValuesShareRightEdgeAndRowHeight() {
        renderProfile()
        val period = compose.onNodeWithText("Period", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        // Capture row height before scrolling: afterwards the row is
        // partly offscreen and its bounds are clipped, not its height.
        val row = compose.onNodeWithContentDescription("Tracking mode, Period")
            .fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("kg, cm", useUnmergedTree = true).performScrollTo()
        compose.waitForIdle()
        val units = compose.onNodeWithText("kg, cm", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        // Value + chevron are one right-edge group: value right edges
        // align whatever the value length (chevrons in one column).
        assertTrue(
            "value right edges differ: ${period.right} vs ${units.right}",
            abs(period.right - units.right) < 3f,
        )
        assertTrue(
            "row height ${row.height}px under 48dp",
            row.height / compose.density.density >= 48f,
        )
    }

    @Test
    fun profileLightThemeLargeFontLastSectionReachable() {
        renderProfile(dark = false, fontScale = 1.3f)
        compose.onNodeWithText("Add your name").assertExists()
        compose.onNodeWithText("Privacy, discretion & terms")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Delete everything")
            .performScrollTo().assertIsDisplayed()
    }

    /**
     * Critique P1-2: at 360dp wide with fontScale 1.3 the long
     * Privacy label must wrap in full (two lines, no visual overflow)
     * instead of ellipsising behind its value, values stay inside the
     * 45% cap (140dp of the 312dp inner width), and every value's
     * right edge lands on the same column — 28dp (gap + 20dp chevron)
     * in from the 336dp inner right edge — so the chevrons form one
     * column whatever the value length. The cycle value is the one
     * deliberate exception to the cap (its label wraps instead) and
     * must stay on one line.
     */
    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h800dp")
    fun profile360dpLargeFontLabelWrapsValueCappedChevronColumn() {
        renderProfile(dark = false, fontScale = 1.3f)
        val density = compose.density.density
        fun dp(px: Float) = px / density

        val cycleNode = compose
            .onNodeWithText("28d cycle · 5d period", useUnmergedTree = true)
        val cycleBounds = cycleNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "cycle value wrapped: height ${dp(cycleBounds.height)}dp",
            dp(cycleBounds.height) <= 34f,
        )
        assertTrue(
            "cycle value right edge ${dp(cycleBounds.right)}dp off column",
            abs(dp(cycleBounds.right) - 308f) < 2f,
        )

        compose.onNodeWithText("Privacy, discretion & terms")
            .performScrollTo()
        compose.waitForIdle()
        val privacyLabelNode = compose
            .onNodeWithText("Privacy, discretion & terms", useUnmergedTree = true)
        val labelBounds = privacyLabelNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "privacy label squeezed to ${dp(labelBounds.width)}dp",
            dp(labelBounds.width) >= 150f,
        )
        assertTrue(
            "privacy label not wrapping to two lines: " +
                "height ${dp(labelBounds.height)}dp",
            dp(labelBounds.height) >= 40f,
        )
        val privacyValue = compose
            .onNodeWithText("Discretion", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "privacy value ${dp(privacyValue.width)}dp over 45% cap",
            dp(privacyValue.width) <= 142f,
        )
        assertTrue(
            "privacy label/value overlap",
            dp(labelBounds.right) <= dp(privacyValue.left) - 8f,
        )
        assertTrue(
            "privacy value right edge ${dp(privacyValue.right)}dp " +
                "off chevron column",
            abs(dp(privacyValue.right) - dp(cycleBounds.right)) < 3f,
        )

        compose.onNodeWithText("Backup").performScrollTo()
        compose.waitForIdle()
        val backupLabel = compose
            .onNodeWithText("Backup", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val backupValue = compose
            .onNodeWithText("No export yet", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "backup value ${dp(backupValue.width)}dp over 45% cap",
            dp(backupValue.width) <= 142f,
        )
        assertTrue(
            "backup label/value overlap",
            dp(backupLabel.right) <= dp(backupValue.left) - 8f,
        )
        assertTrue(
            "backup value right edge ${dp(backupValue.right)}dp " +
                "off chevron column",
            abs(dp(backupValue.right) - dp(cycleBounds.right)) < 3f,
        )
    }

    @Test
    fun profileRendersPregnancyMode() {
        renderProfile(Settings(onboarded = true, mode = Mode.PREGNANCY))
        compose.onNodeWithText("Profile").assertExists()
    }

    // v0.7.1 Round 2: the appointment value is short enough for the
    // row's 45% cap ("Day before"), while the spoken description
    // keeps the full timing including the clock time.
    @Test
    fun appointmentCopyShortValueFullSpoken() {
        val now = LocalDateTime.of(2026, 12, 28, 9, 0)
        val dayBefore = appointmentReminderCopy(now.plusDays(3).withHour(10), now)
        assertEquals("Day before", dayBefore.first)
        assertEquals(
            "Arrives the day before your appointment at 10:00",
            dayBefore.third,
        )
        val twoHours = appointmentReminderCopy(now.plusHours(5), now)
        assertEquals("2 hours before", twoHours.first)
        assertTrue(twoHours.third.contains("at 12:00"))
        assertEquals("Too soon", appointmentReminderCopy(now.plusHours(1), now).first)
        assertEquals("Passed", appointmentReminderCopy(now.minusDays(1), now).first)
        assertEquals("Not set", appointmentReminderCopy(null, now).first)
    }
}

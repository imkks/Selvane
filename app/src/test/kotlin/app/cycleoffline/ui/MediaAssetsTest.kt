package app.cycleoffline.ui

import app.cycleoffline.health.CyclePhase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MediaAssetsTest {

    @Test
    fun `background mapping by mode phase and trimester`() {
        assertEquals("bg_period1", backgroundIdFor(Mode.PERIOD, CyclePhase.PERIOD, 1))
        assertEquals("bg_period2", backgroundIdFor(Mode.PERIOD, CyclePhase.FOLLICULAR, 1))
        assertEquals("bg_period3", backgroundIdFor(Mode.PERIOD, CyclePhase.FERTILE, 1))
        assertEquals("bg_period3", backgroundIdFor(Mode.PERIOD, CyclePhase.OVULATION, 1))
        assertEquals("bg_period1", backgroundIdFor(Mode.PERIOD, CyclePhase.LATE, 1))
        assertEquals("bg_get_pregnant3", backgroundIdFor(Mode.TTC, CyclePhase.FERTILE, 1))
        assertEquals("bg_get_pregnant1", backgroundIdFor(Mode.PREGNANCY, CyclePhase.LUTEAL, 1))
        assertEquals("bg_get_pregnant2", backgroundIdFor(Mode.PREGNANCY, CyclePhase.LUTEAL, 2))
        assertEquals("bg_get_pregnant3", backgroundIdFor(Mode.PREGNANCY, CyclePhase.LUTEAL, 3))
        // Out-of-range trimester coerces, never an unknown id.
        assertEquals("bg_get_pregnant3", backgroundIdFor(Mode.PREGNANCY, CyclePhase.LUTEAL, 9))
    }

    @Test
    fun `generated art mapping by phase and trimester`() {
        assertEquals("hero_menstrual", artIdFor(Mode.PERIOD, CyclePhase.PERIOD, 1))
        assertEquals("hero_menstrual", artIdFor(Mode.TTC, CyclePhase.LATE, 1))
        assertEquals("hero_follicular", artIdFor(Mode.PERIOD, CyclePhase.FOLLICULAR, 1))
        assertEquals("hero_ovulation", artIdFor(Mode.TTC, CyclePhase.OVULATION, 1))
        assertEquals("hero_luteal", artIdFor(Mode.PERIOD, CyclePhase.LUTEAL, 1))
        assertEquals("hero_trimester2", artIdFor(Mode.PREGNANCY, CyclePhase.LUTEAL, 2))
    }
}

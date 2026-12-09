package my.drivebit.utils

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class HeroDatePlaceholdersTest {
    @Test
    fun heroEmptyStartPlaceholder_isTomorrow() {
        assertEquals("11.03.2026", heroEmptyStartPlaceholder(LocalDate(2026, 3, 10)))
    }

    @Test
    fun heroEmptyEndPlaceholder_isEightDaysFromToday() {
        assertEquals("18.03.2026", heroEmptyEndPlaceholder(LocalDate(2026, 3, 10)))
    }

    @Test
    fun formatHeroDateDisplay_formatsIsoDate() {
        assertEquals("25.04.2026", formatHeroDateDisplay("2026-04-25"))
    }
}

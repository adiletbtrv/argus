package com.project.argus.data.tts

import com.project.argus.data.navigation.KyrgyzManeuver
import com.project.argus.domain.model.ObstacleCatalog
import com.project.argus.domain.navigation.IndoorDemoController
import org.junit.Assert.*
import org.junit.Test

class KyrgyzSpeechTextTest {
    @Test
    fun sonarDistanceAndUrgencyRemainExplicit() {
        for (cm in 1..59) {
            assertEquals("Токтоңуз! Тоскоолдук $cm сантиметрде", KyrgyzSpeechText.render("Стоп, препятствие $cm см"))
        }
    }

    @Test
    fun allCatalogItemsHaveSpatialSpeech() {
        for (spec in ObstacleCatalog.specs) {
            val result = KyrgyzSpeechText.render("Слева рядом ${spec.russianName}")
            assertTrue(result, result.startsWith("сол жакта жакын ") && result.endsWith(" бар"))
        }
        assertEquals(
            "алдыда тепкич, оң жакта алыста адам бар",
            KyrgyzSpeechText.render("Впереди лестница, справа вдалеке человек")
        )
    }

    @Test
    fun demonstrationAndPreviewKeepKyrgyzPlaceNames() {
        for (step in IndoorDemoController.DEFAULT_BISHKEK_ROUTE.steps) {
            assertNotEquals(step.instruction, KyrgyzSpeechText.render(step.instruction))
        }
        assertEquals("Багытты карап чыгуу. Оңго бурулуңуз. Чүй", KyrgyzSpeechText.render("Обзор. Оңго бурулуңуз. Чүй"))
        assertEquals("Сиз келдиңиз. Өрүк көчөсү", KyrgyzSpeechText.render("Вы прибыли: Өрүк көчөсү"))
    }

    @Test
    fun maneuverCodesKeepDirectionDistanceAndExitNumber() {
        for (code in 0..13) assertNotNull(KyrgyzManeuver.describe(code, "", 0.0, 0, -1))
        assertNull(KyrgyzManeuver.describe(99, "", 12.0, 0, -1))
        assertEquals("Солго бурулуңуз. Чүй. 48 метр жүрүңүз", KyrgyzManeuver.describe(0, "Чүй", 47.8, 0, 0))
        assertEquals("Оңго бурулуңуз", KyrgyzManeuver.describe(1, "-", 0.0, 0, 0))
        assertTrue(KyrgyzManeuver.describe(7, "", 0.0, 3, 0)!!.endsWith("3"))
        assertEquals("Чыгыш тарапка жүрүңүз", KyrgyzManeuver.describe(11, "", 0.0, 0, 90))
    }
}

package com.project.argus.data.tts

import org.junit.Assert.assertEquals
import org.junit.Test

class RussianSpeechTextTest {
    @Test
    fun `normalizes demo landmarks for Russian speech`() {
        assertEquals(
            "Идите прямо на восток вдоль проспекта Чуй от площади Ала Тоо, 110 метров",
            RussianSpeechText.normalize(
                "Идите прямо на восток вдоль проспекта Чуй от площади Ала-Тоо, 110 метров"
            )
        )
        assertEquals(
            "По проспекту Чуй от площади Ала Тоо",
            RussianSpeechText.normalize("По пр-т Чүй от пл. Ала\u2011Тоо")
        )
    }

    @Test
    fun `inflects road types and expands GPS`() {
        assertEquals(
            "Улица Пушкина, до проспекта Чуй. Сигнал джи пи эс потерян.",
            RussianSpeechText.normalize("Ул. Пушкина, до просп. Чүй. Сигнал GPS потерян.")
        )
        assertEquals(
            "Идите мимо улицы Токтогула к площади Ала Тоо.",
            RussianSpeechText.normalize("Идите мимо ул. Токтогула к пл. Ала-Тоо.")
        )
    }

    @Test
    fun `preserves unknown names, identifier fragments and ordinary text`() {
        val text = "Стойте. Ближайшая улица - Токтогул. Чүйская область, GPS2, AGPS, Ала-Арча."
        assertEquals(text, RussianSpeechText.normalize(text))
        assertEquals("От пл. шум", RussianSpeechText.normalize("От пл. шум"))
    }
}

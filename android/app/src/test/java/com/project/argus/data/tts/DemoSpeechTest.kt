package com.project.argus.data.tts

import com.project.argus.domain.navigation.IndoorDemoController
import org.junit.Assert.*
import org.junit.Test

class DemoSpeechTest {
    @Test fun russianDistanceForms() {
        for ((n, unit) in mapOf(11 to "сантиметров", 21 to "сантиметр", 22 to "сантиметра", 55 to "сантиметров")) {
            assertEquals("Стоп, препятствие $n $unit", RussianSpeechText.normalize("Стоп, препятствие $n см"))
        }
    }

    @Test fun offlineRouteAndUrgentPromptsHaveEnglishText() {
        for (step in IndoorDemoController.DEFAULT_BISHKEK_ROUTE.steps) {
            assertNotEquals(step.instruction, EnglishSpeechText.render(step.instruction))
        }
        for (cm in 1..59) {
            assertEquals("Stop! Obstacle $cm centimeters away", EnglishSpeechText.render("Стоп, препятствие $cm см"))
        }
    }
}

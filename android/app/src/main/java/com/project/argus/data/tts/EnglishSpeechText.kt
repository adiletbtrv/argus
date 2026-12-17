package com.project.argus.data.tts

internal object EnglishSpeechText {
    private val distance = Regex("""(?:Стоп, препятствие |Внимание, близко препятствие: )(\d+) см!?""")
    private val prompts = mapOf(
        "Темно. Добавьте света и повторите" to "Too dark. Add light and try again",
        "Не уверен. Повторите съемку" to "Uncertain result. Scan again",
        "Система Argus готова к работе." to "Argus is ready.",
        "Камера доступна для описания по запросу." to "Camera ready.",
        "Без доступа к камере описание недоступно. Маршруты работают." to "Camera permission denied. Routes are still available.",
        "Камера недоступна" to "Camera unavailable",
        "Нужен доступ к камере" to "Allow camera access",
        "Не удалось запустить анализ камеры" to "Could not start camera analysis",
        "Не удалось получить и обработать кадр. Попробуйте еще раз" to "Could not process the frame. Try again",
        "Не удалось получить изображение" to "Could not capture an image",
        "Не удалось распознать объекты впереди" to "No objects recognized ahead",
        "Маршрут остановлен" to "Route stopped",
        "Пункт назначения не распознан" to "Destination not recognized",
        "Геопозиция недоступна" to "Location unavailable",
        "Навигация недоступна" to "Navigation unavailable",
        "Не удалось найти адрес" to "Address not found",
        "Не удалось построить маршрут" to "Could not plan a route",
        "Осторожно, слева преграда!" to "Caution, obstacle on the left!",
        "Осторожно, справа преграда!" to "Caution, obstacle on the right!",
        "Осторожно, впереди лестница!" to "Caution, stairs ahead!",
        "Внимание, стена прямо по курсу!" to "Caution, wall ahead!",
        "впереди лестница" to "stairs ahead",
        "впереди глухая стена" to "wall ahead",
        "впереди дверной проем" to "doorway ahead",
        "Идите прямо на восток вдоль проспекта Чуй от площади Ала-Тоо, 110 метров" to "Walk east along Chuy Avenue from Ala-Too Square for 110 meters",
        "Продолжайте движение прямо мимо Исторического музея, 95 метров" to "Continue past the History Museum for 95 meters",
        "На регулируемом переходе поверните налево к улице Пушкина, 65 метров" to "At the traffic lights turn left toward Pushkin Street for 65 meters",
        "Поверните направо на аллею Дубового парка, 80 метров" to "Turn right onto the Oak Park path for 80 meters",
        "Пройдите прямо до главного входа в Дубовый парк, 30 метров" to "Continue to the main entrance of Oak Park for 30 meters",
        "Голосовые подсказки включены. Площадь Ала-Тоо, проспект Чуй." to "Voice guidance is on. Ala-Too Square, Chuy Avenue."
    )
    private val scene = mapOf(
        "человек" to "person",
        "машина" to "car",
        "автобус" to "bus",
        "грузовик" to "truck",
        "мотоцикл" to "motorcycle",
        "велосипед" to "bicycle",
        "собака" to "dog",
        "кошка" to "cat",
        "стул" to "chair",
        "диван" to "sofa",
        "скамейка" to "bench",
        "стол" to "table",
        "кровать" to "bed",
        "растение" to "plant",
        "чемодан" to "suitcase",
        "рюкзак" to "backpack",
        "гидрант" to "hydrant",
        "дорожный знак" to "road sign",
        "светофор" to "traffic light",
        "столбик" to "bollard",
        "сумка" to "bag",
        "зонт" to "umbrella",
        "мяч" to "ball",
        "слева" to "left",
        "справа" to "right",
        "прямо" to "ahead",
        "вплотную" to "very close",
        "рядом" to "nearby",
        "вдалеке" to "distant"
    )

    fun render(text: String): String {
        distance.matchEntire(text)?.let { return "Stop! Obstacle " + it.groupValues[1] + " centimeters away" }
        prompts[text]?.let { return it }
        if (text.startsWith("Вплотную, ")) {
            scene[text.substringAfter(", ").trimEnd('!')]?.let { return "Very close, $it!" }
        }
        if (text.startsWith("Впереди ") || text.startsWith("Прямо ")) {
            val item = scene[text.substringAfter(' ').substringBefore(',')]
            if (item != null) return when {
                text.endsWith("обойдите слева") -> "$item ahead. Pass on the left"
                text.endsWith("обойдите справа") -> "$item ahead. Pass on the right"
                else -> "$item ahead"
            }
        }
        if (text.startsWith("Обзор. ")) return "Preview. " + render(text.substringAfter(". "))
        if (text.startsWith("Маршрут до ")) {
            val place = text.removePrefix("Маршрут до ").substringBefore(". ")
            return "Route to " + place.replace("Дубовый парк", "Oak Park") + ". " + render(text.substringAfter(". ", ""))
        }
        if (text.startsWith("Вы прибыли: ")) return "You arrived at " + text.substringAfter(": ").replace("Дубовый парк", "Oak Park")
        if (text.endsWith(". Можно включить демо-маршрут")) return render(text.substringBefore(". Можно")) + ". Try the demo route"
        return text.split(", ").joinToString(", ") { part ->
            val lower = part.lowercase()
            val words = lower.split(' ', limit = 3)
            prompts[lower] ?: if (words.size == 3 && words.all { it in scene }) {
                words.joinToString(" ") { scene.getValue(it) }
            } else part
        }
    }
}

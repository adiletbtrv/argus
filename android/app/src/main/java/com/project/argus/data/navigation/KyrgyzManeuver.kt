package com.project.argus.data.navigation

import kotlin.math.roundToInt

// ORS instruction types carry direction independently of the response language.
internal object KyrgyzManeuver {
    private val directions = listOf(
        "түндүк", "түндүк-чыгыш", "чыгыш", "түштүк-чыгыш",
        "түштүк", "түштүк-батыш", "батыш", "түндүк-батыш"
    )

    fun describe(type: Int, road: String, meters: Double, exit: Int, bearing: Int): String? {
        val action = when (type) {
            0 -> "Солго бурулуңуз"
            1 -> "Оңго бурулуңуз"
            2 -> "Кескин солго бурулуңуз"
            3 -> "Кескин оңго бурулуңуз"
            4 -> "Бир аз солго бурулуңуз"
            5 -> "Бир аз оңго бурулуңуз"
            6 -> "Түз жүрүңүз"
            7 -> if (exit > 0) "Айлампага кириңиз. Чыгуунун номери $exit" else "Айлампага кириңиз"
            8 -> "Айлампадан чыгыңыз"
            9 -> "Артка бурулуңуз"
            10 -> return "Көздөгөн жерге келдиңиз"
            11 -> if (bearing in 0..360) {
                val direction = directions[((bearing + 22) / 45) % 8]
                "$direction тарапка жүрүңүз".replaceFirstChar { it.uppercaseChar() }
            } else "Жолду баштаңыз"
            12 -> "Сол тарапты карманыңыз"
            13 -> "Оң тарапты карманыңыз"
            else -> return null
        }
        return buildString {
            append(action)
            if (road.isNotBlank() && road !in setOf("-", "null", "unknown")) append(". $road")
            if (meters.isFinite() && meters >= 1) append(". ${meters.roundToInt()} метр жүрүңүз")
        }
    }
}

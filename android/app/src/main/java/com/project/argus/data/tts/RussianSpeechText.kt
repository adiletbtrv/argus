package com.project.argus.data.tts

internal object RussianSpeechText {
    private val centimeters = Regex("""(?<!\d)(\d{1,3}) см(?![\p{L}\p{N}])""")
    private val chuy = Regex("""(?<![\p{L}\p{N}])Чүй(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
    private val alaToo = Regex("""(?<![\p{L}\p{N}])Ала[-\u2010-\u2011]Тоо(?![\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
    private val gps = Regex("""(?<![\p{L}\p{N}])GPS(?![\p{L}\p{N}])""")
    private val roadAbbreviation = Regex(
        """(?<![\p{L}\p{N}])(?:(по|к|до|от|вдоль|мимо)(\h+)|(^|(?<=[,;])\h*))(ул\.|просп\.|пр-т\.?|пл\.)(?=\h+(?-i:\p{Lu}))""",
        RegexOption.IGNORE_CASE
    )

    private val roadForms = mapOf(
        "ул" to RoadForms("улица", "улице", "улицы"),
        "просп" to RoadForms("проспект", "проспекту", "проспекта"),
        "пр-т" to RoadForms("проспект", "проспекту", "проспекта"),
        "пл" to RoadForms("площадь", "площади", "площади")
    )

    fun normalize(text: String): String {
        val names = alaToo.replace(chuy.replace(text, "Чуй"), "Ала Тоо")
        val roads = roadAbbreviation.replace(names) { match ->
            val (preposition, spacing, labelSpacing, abbreviation) = match.destructured
            val forms = roadForms.getValue(abbreviation.trimEnd('.').lowercase())
            when (preposition.lowercase()) {
                "по", "к" -> preposition + spacing + forms.dative
                "до", "от", "вдоль", "мимо" -> preposition + spacing + forms.genitive
                else -> labelSpacing + forms.nominative.replaceFirstChar {
                    if (abbreviation.first().isUpperCase()) it.uppercaseChar() else it
                }
            }
        }
        return centimeters.replace(gps.replace(roads, "джи пи эс")) { match ->
            val n = match.groupValues[1].toInt()
            val unit = when {
                n % 100 in 11..14 -> "сантиметров"
                n % 10 == 1 -> "сантиметр"
                n % 10 in 2..4 -> "сантиметра"
                else -> "сантиметров"
            }
            "$n $unit"
        }
    }

    private data class RoadForms(val nominative: String, val dative: String, val genitive: String)
}

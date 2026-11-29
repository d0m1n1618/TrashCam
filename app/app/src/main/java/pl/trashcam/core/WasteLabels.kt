package pl.trashcam.core

/** Pojemnik dla klasy, z pliku `bin_mapping.json`. */
data class BinInfo(val fraction: String, val container: String)

object WasteLabels {

    private val POLISH_NAMES = mapOf(
        "cardboard" to "Karton",
        "glass" to "Szkło",
        "metal" to "Metal",
        "paper" to "Papier",
        "plastic" to "Plastik",
        "trash" to "Zmieszane",
    )

    /** Polska nazwa klasy z `labels.txt`; nieznaną klasę pokazujemy tak, jak jest w pliku. */
    fun displayName(label: String): String = POLISH_NAMES[label] ?: label

    const val NEUTRAL = 0xFF8E959C.toInt()
    private const val BLACK = 0xFF2B2B2B.toInt()

    private val COLORS = listOf(
        "niebiesk" to 0xFF2F80ED.toInt(),
        "zielon" to 0xFF27AE60.toInt(),
        "biał" to 0xFFF2F2F2.toInt(),
        "żółt" to 0xFFF2C94C.toInt(),
        "czarn" to BLACK,
        "brąz" to 0xFF8D5A2B.toInt(),
    )

    /** Kolor pojemnika z opisu w `bin_mapping.json`; przy kilku (np. "zielony lub biały") pierwszy z nich. */
    fun binColor(container: String): Int {
        val text = container.lowercase()
        return COLORS.map { (stem, color) -> text.indexOf(stem) to color }
            .filter { it.first >= 0 }
            .minByOrNull { it.first }?.second ?: NEUTRAL
    }

    /** Kolor rogów kwadratu: czarny pojemnik rysujemy jasnoszaro, żeby był widoczny na obrazie z kamery. */
    fun squareColor(binColor: Int): Int = if (binColor == BLACK) 0xFFB8BEC4.toInt() else binColor
}

package pl.trashcam.ml

import android.content.Context
import org.json.JSONObject
import pl.trashcam.core.BinInfo

/** Kolejność klas (`labels.txt`) i pojemniki (`bin_mapping.json`). */
class ModelLabels(val labels: List<String>, private val bins: Map<String, BinInfo>) {

    fun bin(label: String): BinInfo? = bins[label]

    companion object {
        fun load(context: Context): ModelLabels {
            val labels = context.assets.open("labels.txt").bufferedReader().use { it.readLines() }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val json = JSONObject(context.assets.open("bin_mapping.json").bufferedReader().use { it.readText() })
            val bins = json.keys().asSequence().associateWith { key ->
                val o = json.getJSONObject(key)
                BinInfo(fraction = o.optString("frakcja"), container = o.optString("pojemnik"))
            }
            return ModelLabels(labels, bins)
        }
    }
}

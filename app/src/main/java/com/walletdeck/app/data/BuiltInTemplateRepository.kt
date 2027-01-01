package com.walletdeck.app.data

import android.content.Context
import android.graphics.Color as AndroidColor
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BuiltInTemplateCatalog(
    val version: Int = 1,
    val templates: List<BuiltInCardTemplate> = emptyList()
)

@Serializable
data class BuiltInCardTemplate(
    val id: String,
    val category: String,
    val bankName: String,
    val name: String,
    val cardType: String,
    val network: String,
    val drawableName: String? = null,
    val fallbackGradientId: String = "cmb_red",
    val backStartHex: String = "#171B24",
    val backEndHex: String = "#0E1118",
    val accentHex: String = "#60A5FA",
    val customerServicePhone: String = ""
) {
    fun cardTypeEnum(): CardType = CardType.fromCode(cardType)

    fun networkEnum(): CardNetwork = CardNetwork.fromCode(network)

    fun backStartArgb(): Int = parseHexOrDefault(backStartHex, 0xFF171B24.toInt())

    fun backEndArgb(): Int = parseHexOrDefault(backEndHex, 0xFF0E1118.toInt())

    fun accentArgb(): Int = parseHexOrDefault(accentHex, 0xFF60A5FA.toInt())

    private fun parseHexOrDefault(hex: String, fallback: Int): Int =
        runCatching { AndroidColor.parseColor(hex) }.getOrDefault(fallback)
}

object BuiltInTemplateRepository {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedTemplates: List<BuiltInCardTemplate>? = null

    fun getTemplates(context: Context): List<BuiltInCardTemplate> {
        cachedTemplates?.let { return it }
        return synchronized(this) {
            cachedTemplates ?: loadFromAssets(context).also { cachedTemplates = it }
        }
    }

    private fun loadFromAssets(context: Context): List<BuiltInCardTemplate> {
        return runCatching {
            val raw = context.assets.open("card_templates.json")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            json.decodeFromString<BuiltInTemplateCatalog>(raw).templates
        }.getOrDefault(emptyList())
    }

    fun resolveDrawableResId(context: Context, drawableName: String?): Int {
        if (drawableName.isNullOrBlank()) return 0
        return context.resources.getIdentifier(drawableName, "drawable", context.packageName)
    }
}

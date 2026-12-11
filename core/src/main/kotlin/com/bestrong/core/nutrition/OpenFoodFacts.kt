package com.bestrong.core.nutrition

import java.net.URLEncoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * Open Food Facts (https://world.openfoodfacts.org, datos con licencia ODbL): buscar alimentos por nombre o por código
 * de barras para no tener que escribir sus valores a mano. Aquí solo se construyen las direcciones y se leen las
 * respuestas; la descarga la hace la app y solo cuando el usuario busca o escanea. No se envía nada suyo: solo el
 * texto buscado o el código.
 */
object OpenFoodFacts {
    private const val BASE = "https://world.openfoodfacts.org"
    private const val KJ_PER_KCAL = 4.184
    const val PAGE_SIZE = 20
    private val FIELDS = listOf("code", "product_name", "brands", "nutriments", "serving_quantity")
    private val json = Json { ignoreUnknownKeys = true }

    /** Un código de barras válido (EAN-8, UPC, EAN-13, GTIN-14), sin espacios; null si no lo es. */
    fun cleanBarcode(raw: String): String? = raw.filter { !it.isWhitespace() }.takeIf { it.length in 8..14 && it.all(Char::isDigit) }

    fun productUrl(barcode: String, lang: String): String =
        "$BASE/api/v2/product/$barcode.json?fields=${fields(lang)}&lc=$lang"

    fun searchUrl(query: String, lang: String): String =
        "$BASE/cgi/search.pl?search_terms=${URLEncoder.encode(query.trim(), "UTF-8")}&search_simple=1&action=process&json=1" +
            "&page_size=$PAGE_SIZE&fields=${fields(lang)}&lc=$lang"

    private fun fields(lang: String) = (FIELDS + "product_name_$lang").joinToString(",")

    /** El producto de una respuesta de código de barras; null si no existe o no trae kcal. */
    fun parseProduct(body: String, lang: String): Food? = runCatching {
        val root = json.parseToJsonElement(body).jsonObject
        root["product"]?.let { it as? JsonObject }?.let { toFood(it, lang) }
    }.getOrNull()

    /** Los productos de una búsqueda que traen kcal (los demás no sirven para contar). */
    fun parseSearch(body: String, lang: String): List<Food> = runCatching {
        json.parseToJsonElement(body).jsonObject["products"]?.jsonArray.orEmpty().mapNotNull { (it as? JsonObject)?.let { p -> toFood(p, lang) } }
    }.getOrDefault(emptyList()).distinctBy { it.id }

    private fun toFood(p: JsonObject, lang: String): Food? {
        val code = p.text("code")
        val name = (p.text("product_name_$lang") ?: p.text("product_name"))?.trim()?.takeIf { it.isNotEmpty() }
        val n = p["nutriments"] as? JsonObject ?: JsonObject(emptyMap())
        val kcal = n.number("energy-kcal_100g") ?: n.number("energy_100g")?.div(KJ_PER_KCAL)
        if (code == null || name == null || kcal == null) return null
        val brand = p.text("brands")?.substringBefore(',')?.trim()?.takeIf { it.isNotEmpty() && !name.contains(it, ignoreCase = true) }
        return Food(
            id = idFor(code),
            name = listOfNotNull(name, brand).joinToString(" · ").take(MAX_NAME),
            kcal = kcal,
            proteinG = n.number("proteins_100g") ?: 0.0,
            carbsG = n.number("carbohydrates_100g") ?: 0.0,
            fatG = n.number("fat_100g") ?: 0.0,
            servingG = p.number("serving_quantity")?.takeIf { it > 0 },
        )
    }

    /** El mismo producto añadido dos veces es el mismo alimento (no se duplica en «Mis alimentos»). */
    fun idFor(barcode: String) = "off_$barcode"

    private const val MAX_NAME = 80

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.content?.takeIf { it != "null" }

    private fun JsonObject.number(key: String): Double? = (this[key] as? JsonPrimitive)?.content?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it >= 0 && it.isFinite() }
}

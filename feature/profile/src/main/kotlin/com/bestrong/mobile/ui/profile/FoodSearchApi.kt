package com.bestrong.mobile.ui.profile

import com.bestrong.core.nutrition.Food
import com.bestrong.core.nutrition.OpenFoodFacts
import java.io.FileNotFoundException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Descarga de Open Food Facts (propuesta #11): solo cuando el usuario busca un alimento o escanea un código. Se envía
 * únicamente el texto buscado o el código de barras, con el agente de usuario que pide Open Food Facts; ningún dato
 * del usuario ni identificador.
 */
object FoodSearchApi {
    private const val TIMEOUT_MS = 15_000
    private const val USER_AGENT = "BeStrong Android - https://github.com/JMRMINGORANCE/BeStrong"
    private const val MAX_BYTES = 2_000_000
    private const val BUFFER = 16 * 1024

    suspend fun search(query: String, lang: String): List<Food> = OpenFoodFacts.parseSearch(get(OpenFoodFacts.searchUrl(query, lang)), lang)

    /** El producto del código; null si Open Food Facts no lo tiene (o no trae kcal). */
    suspend fun byBarcode(barcode: String, lang: String): Food? =
        runCatching { get(OpenFoodFacts.productUrl(barcode, lang)) }
            // 404: el producto no está en la base de datos
            .recover { if (it is FileNotFoundException) "" else throw it }
            .getOrThrow()
            .let { OpenFoodFacts.parseProduct(it, lang) }

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        try {
            conn.inputStream.use { input ->
                // Por si acaso: una respuesta enorme no se lee entera
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(BUFFER)
                while (out.size() < MAX_BYTES) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
                out.toByteArray().decodeToString()
            }
        } finally {
            conn.disconnect()
        }
    }
}

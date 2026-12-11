package com.bestrong.core

import com.bestrong.core.nutrition.OpenFoodFacts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Propuesta #11: leer alimentos de Open Food Facts. */
class OpenFoodFactsTest {
    @Test fun product() {
        val body = """
            {"code":"8410000000000","status":1,"product":{"code":"8410000000000","product_name":"Yogur natural","product_name_es":"Yogur natural","brands":"Marca, Otra",
             "serving_quantity":"125","nutriments":{"energy-kcal_100g":61,"proteins_100g":"3.5","carbohydrates_100g":4.7,"fat_100g":3.2}}}
        """.trimIndent()
        val f = OpenFoodFacts.parseProduct(body, "es")!!
        assertEquals("off_8410000000000", f.id)
        assertEquals("Yogur natural · Marca", f.name)
        assertEquals(61.0, f.kcal, 1e-9)
        assertEquals(3.5, f.proteinG, 1e-9)
        assertEquals(125.0, f.servingG!!, 1e-9)
    }

    @Test fun kilojoulesAndMissingValues() {
        val body = """{"products":[
            {"code":"1234567890123","product_name":"Pan","nutriments":{"energy_100g":1046}},
            {"code":"1234567890124","product_name":"Sin datos","nutriments":{}},
            {"code":"1234567890125","product_name":"","nutriments":{"energy-kcal_100g":10}},
            {"code":"1234567890123","product_name":"Pan","nutriments":{"energy_100g":1046}}
        ]}"""
        val list = OpenFoodFacts.parseSearch(body, "en")
        assertEquals(1, list.size)
        assertEquals(250.0, list[0].kcal, 0.1)
        assertEquals(0.0, list[0].proteinG, 1e-9)
        assertNull(list[0].servingG)
    }

    @Test fun notFoundAndBadJson() {
        assertNull(OpenFoodFacts.parseProduct("""{"status":0,"status_verbose":"product not found"}""", "es"))
        assertNull(OpenFoodFacts.parseProduct("", "es"))
        assertTrue(OpenFoodFacts.parseSearch("<html>", "es").isEmpty())
    }

    @Test fun barcodesAndUrls() {
        assertEquals("8410000000000", OpenFoodFacts.cleanBarcode(" 8410000 000000 "))
        assertNull(OpenFoodFacts.cleanBarcode("yogur"))
        assertNull(OpenFoodFacts.cleanBarcode("1234"))
        assertTrue(OpenFoodFacts.searchUrl("pan integral", "es").contains("search_terms=pan+integral"))
        assertTrue(OpenFoodFacts.productUrl("8410000000000", "es").startsWith("https://world.openfoodfacts.org/api/v2/product/8410000000000.json"))
    }
}

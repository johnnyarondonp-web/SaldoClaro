package com.example

import com.example.domain.ExpenseCategory
import com.example.domain.ExpenseIconClassifier
import com.example.domain.ExpenseIconMatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseIconClassifierTest {

    @Test
    fun matchesFarmatodoBrand() {
        val match = ExpenseIconClassifier.classify("Farmatodo")
        assertTrue(match is ExpenseIconMatch.Brand)
        val brand = (match as ExpenseIconMatch.Brand).entry
        assertEquals("farmatodo", brand.id)
        assertEquals("logo_farmatodo", brand.logoResName)
        assertEquals(ExpenseCategory.FARMACIA, brand.fallbackCategory)
    }

    @Test
    fun brandBeatsCategoryInHeladoDeKfc() {
        val match = ExpenseIconClassifier.classify("helado de KFC")
        assertTrue(match is ExpenseIconMatch.Brand)
        assertEquals("kfc", (match as ExpenseIconMatch.Brand).entry.id)
    }

    @Test
    fun matchesHambuguesaTypoAndBurger() {
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.HAMBURGUESA),
            ExpenseIconClassifier.classify("hambuguesa")
        )
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.HAMBURGUESA),
            ExpenseIconClassifier.classify("Combo burger doble")
        )
        assertEquals(
            "kfc",
            (ExpenseIconClassifier.classify("Combo en FKC") as ExpenseIconMatch.Brand).entry.id
        )
        assertEquals(
            "cashea",
            (ExpenseIconClassifier.classify("Cuota de cachea") as ExpenseIconMatch.Brand).entry.id
        )
    }

    @Test
    fun normalizesAccentsUppercaseApostrophesAndPunctuation() {
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.CAFE),
            ExpenseIconClassifier.classify("CAFÉ con leche!")
        )
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.PANADERIA),
            ExpenseIconClassifier.classify("Panadería de la esquina")
        )
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.AUTOBUS),
            ExpenseIconClassifier.classify("AUTOBÚS al centro")
        )
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.TELEFONO),
            ExpenseIconClassifier.classify("Saldo de TELÉFONO")
        )
        assertEquals(
            "garzon",
            (ExpenseIconClassifier.classify("Compras en GARZÓN!!!") as ExpenseIconMatch.Brand).entry.id
        )
        assertEquals(
            "tio_rico",
            (ExpenseIconClassifier.classify("Paleta TÍO RICO") as ExpenseIconMatch.Brand).entry.id
        )
        assertEquals(
            "arturos",
            (ExpenseIconClassifier.classify("ARTURO'S pollo frito") as ExpenseIconMatch.Brand).entry.id
        )
        assertEquals(
            "mcdonalds",
            (ExpenseIconClassifier.classify("McDonald’s desayuno") as ExpenseIconMatch.Brand).entry.id
        )
    }

    @Test
    fun returnsGenericWhenNoMatchExists() {
        assertEquals(ExpenseIconMatch.Generic, ExpenseIconClassifier.classify("Regalo sorpresa"))
        assertEquals(ExpenseIconMatch.Generic, ExpenseIconClassifier.classify("   "))
        assertEquals(ExpenseIconMatch.Generic, ExpenseIconClassifier.classify("Pago vario #123"))
    }

    @Test
    fun avoidsFalsePositivesForWordsInsideOtherWordsAndCommonWords() {
        // Common words that look like ambiguous brands: Gama, Forum, Inter, EFE
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.TELEFONO),
            ExpenseIconClassifier.classify("Teléfono de alta gama")
        )
        assertEquals(
            ExpenseIconMatch.Generic,
            ExpenseIconClassifier.classify("Entrada al forum cultural")
        )
        assertEquals(
            ExpenseIconMatch.Generic,
            ExpenseIconClassifier.classify("Intercambio de tarjetas")
        )
        assertEquals(
            ExpenseIconMatch.Generic,
            ExpenseIconClassifier.classify("Pago en efectivo")
        )
        assertEquals(
            ExpenseIconMatch.Generic,
            ExpenseIconClassifier.classify("Efecto visual")
        )

        // Words contained inside other words must NOT match category keywords
        assertEquals(
            ExpenseIconMatch.Generic,
            ExpenseIconClassifier.classify("Paraguas azul")
        )
        assertEquals(
            ExpenseIconMatch.Generic,
            ExpenseIconClassifier.classify("Cafetera nueva")
        )
        assertEquals(
            ExpenseIconMatch.Generic,
            ExpenseIconClassifier.classify("Ropero de madera")
        )
        assertEquals(
            ExpenseIconMatch.Generic,
            ExpenseIconClassifier.classify("Buscar llaves")
        )
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.COMIDA),
            ExpenseIconClassifier.classify("Comida saludable")
        )
    }

    @Test
    fun specificPhrasesMatchAmbiguousBrands() {
        assertEquals(
            "excelsior_gama",
            (ExpenseIconClassifier.classify("Compra en Excelsior Gama") as ExpenseIconMatch.Brand).entry.id
        )
        assertEquals(
            "forum",
            (ExpenseIconClassifier.classify("Mercado en supermercado Forum") as ExpenseIconMatch.Brand).entry.id
        )
        assertEquals(
            "inter",
            (ExpenseIconClassifier.classify("Pago de factura Inter del mes") as ExpenseIconMatch.Brand).entry.id
        )
        assertEquals(
            "efe",
            (ExpenseIconClassifier.classify("Helados EFE de fresa") as ExpenseIconMatch.Brand).entry.id
        )
    }

    @Test
    fun firstMatchWinsWithinSamePriorityTier() {
        assertEquals(
            "farmatodo",
            (ExpenseIconClassifier.classify("Farmatodo y luego Locatel") as ExpenseIconMatch.Brand).entry.id
        )
        assertEquals(
            "locatel",
            (ExpenseIconClassifier.classify("Locatel y luego Farmatodo") as ExpenseIconMatch.Brand).entry.id
        )
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.PIZZA),
            ExpenseIconClassifier.classify("Pizza con café")
        )
        assertEquals(
            ExpenseIconMatch.Category(ExpenseCategory.CAFE),
            ExpenseIconClassifier.classify("Café con pizza")
        )
    }

    @Test
    fun bdvAlwaysWinsAndTriunfobetUsdtAndPhrasesMatchAcrossMovements() {
        // BDV ALWAYS wins even alongside other brands or inside phrases
        assertEquals("bdv", ExpenseIconClassifier.classifyBrandOnly("Transferencia BDV")?.id)
        assertEquals("bdv", ExpenseIconClassifier.classifyBrandOnly("Compra en Farmatodo BDV")?.id)
        assertEquals("bdv", ExpenseIconClassifier.classifyBrandOnly("Pago desde Banco de Venezuela")?.id)
        assertEquals(
            "bdv",
            (ExpenseIconClassifier.classify("Pago móvil en BDV") as ExpenseIconMatch.Brand).entry.id
        )

        // TriunfoBet matches triunfobet and parley variants
        assertEquals("triunfobet", ExpenseIconClassifier.classifyBrandOnly("Triunfobet")?.id)
        assertEquals("triunfobet", ExpenseIconClassifier.classifyBrandOnly("Parley NBA de hoy")?.id)
        assertEquals("triunfobet", ExpenseIconClassifier.classifyBrandOnly("Ganancia de parley")?.id)
        assertEquals(
            "triunfobet",
            (ExpenseIconClassifier.classify("Recarga en Triunfo Bet") as ExpenseIconMatch.Brand).entry.id
        )

        // USDT matches anywhere in a phrase
        assertEquals("usdt", ExpenseIconClassifier.classifyBrandOnly("Venta P2P USDT")?.id)
        assertEquals("usdt", ExpenseIconClassifier.classifyBrandOnly("Cambio de 50 USDT")?.id)

        // Existing brands also match inside phrases (not only standalone)
        assertEquals("farmatodo", ExpenseIconClassifier.classifyBrandOnly("Chuchería en Farmatodo")?.id)
        assertNull(ExpenseIconClassifier.classifyBrandOnly("Hamburguesa con queso"))
        assertNull(ExpenseIconClassifier.classifyBrandOnly("Regalo sorpresa"))
    }

    @Test
    fun allThirtyFiveBrandsAndTwentyCategoriesAreReachable() {
        assertEquals(35, ExpenseIconClassifier.brandCatalog.size)
        assertEquals(20, ExpenseIconClassifier.categoryCatalog.size)

        val sampleBrands = mapOf(
            "Transferencia BDV" to "bdv",
            "Parley Triunfobet" to "triunfobet",
            "Cambio USDT" to "usdt",
            "Farmatodo" to "farmatodo",
            "Farmago" to "farmago",
            "Locatel" to "locatel",
            "Farmacias SAAS" to "farmacias_saas",
            "Makro" to "makro",
            "Garzón" to "garzon",
            "Central Madeirense" to "central_madeirense",
            "Excelsior Gama" to "excelsior_gama",
            "Supermercado Forum" to "forum",
            "Traki" to "traki",
            "Daka" to "daka",
            "Arturo's" to "arturos",
            "Churromania" to "churromania",
            "KFC" to "kfc",
            "McDonald's" to "mcdonalds",
            "Burger King" to "burger_king",
            "Subway" to "subway",
            "Tío Rico" to "tio_rico",
            "Helados EFE" to "efe",
            "Yummy" to "yummy",
            "Ridery" to "ridery",
            "Yango" to "yango",
            "Cashea" to "cashea",
            "PedidosYa" to "pedidosya",
            "Movistar" to "movistar",
            "Digitel" to "digitel",
            "Movilnet" to "movilnet",
            "Factura Inter" to "inter",
            "Cantv" to "cantv",
            "Netflix" to "netflix",
            "Spotify" to "spotify",
            "YouTube" to "youtube"
        )
        sampleBrands.forEach { (input, expectedId) ->
            val result = ExpenseIconClassifier.classify(input)
            assertTrue("Expected brand for '$input' but got $result", result is ExpenseIconMatch.Brand)
            assertEquals(expectedId, (result as ExpenseIconMatch.Brand).entry.id)
        }

        val sampleCategories = mapOf(
            "Hamburguesa" to ExpenseCategory.HAMBURGUESA,
            "Pizza familiar" to ExpenseCategory.PIZZA,
            "Almuerzo ejecutivo" to ExpenseCategory.COMIDA,
            "Helado de vainilla" to ExpenseCategory.HELADO,
            "Café marrón" to ExpenseCategory.CAFE,
            "Panadería" to ExpenseCategory.PANADERIA,
            "Mercado semanal" to ExpenseCategory.MERCADO,
            "Farmacia del barrio" to ExpenseCategory.FARMACIA,
            "Ropa nueva" to ExpenseCategory.ROPA,
            "Gasolina tanque lleno" to ExpenseCategory.GASOLINA,
            "Taxi al centro" to ExpenseCategory.TAXI,
            "Autobús" to ExpenseCategory.AUTOBUS,
            "Recarga teléfono" to ExpenseCategory.TELEFONO,
            "Internet fibra" to ExpenseCategory.INTERNET,
            "Recibo electricidad" to ExpenseCategory.ELECTRICIDAD,
            "Botellón de agua" to ExpenseCategory.AGUA,
            "Alquiler vivienda" to ExpenseCategory.VIVIENDA,
            "Consulta de salud" to ExpenseCategory.SALUD,
            "Mensualidad estudios" to ExpenseCategory.ESTUDIOS,
            "Gimnasio del mes" to ExpenseCategory.GIMNASIO
        )
        sampleCategories.forEach { (input, expectedCategory) ->
            assertEquals(
                "Mismatch for '$input'",
                ExpenseIconMatch.Category(expectedCategory),
                ExpenseIconClassifier.classify(input)
            )
        }
    }
}

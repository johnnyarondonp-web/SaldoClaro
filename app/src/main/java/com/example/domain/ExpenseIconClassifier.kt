package com.example.domain

import java.text.Normalizer
import java.util.Locale

enum class ExpenseCategory(val label: String) {
    HAMBURGUESA("Hamburguesa"),
    PIZZA("Pizza"),
    COMIDA("Comida"),
    HELADO("Helado"),
    CAFE("Café"),
    PANADERIA("Panadería"),
    MERCADO("Mercado"),
    FARMACIA("Farmacia"),
    ROPA("Ropa"),
    GASOLINA("Gasolina"),
    TAXI("Taxi"),
    AUTOBUS("Autobús"),
    TELEFONO("Teléfono"),
    INTERNET("Internet"),
    ELECTRICIDAD("Electricidad"),
    AGUA("Agua"),
    VIVIENDA("Vivienda"),
    SALUD("Salud"),
    ESTUDIOS("Estudios"),
    GIMNASIO("Gimnasio")
}

data class BrandEntry(
    val id: String,
    val displayName: String,
    val logoResName: String,
    val fallbackCategory: ExpenseCategory,
    val aliases: List<String>
)

data class CategoryEntry(
    val category: ExpenseCategory,
    val aliases: List<String>
)

sealed interface ExpenseIconMatch {
    data class Brand(val entry: BrandEntry) : ExpenseIconMatch
    data class Category(val category: ExpenseCategory) : ExpenseIconMatch
    data object Generic : ExpenseIconMatch
}

object ExpenseIconClassifier {

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val APOSTROPHES_REGEX = Regex("['’‘`´]")
    private val NON_ALPHANUMERIC_REGEX = Regex("[^a-z0-9]+")

    val brandCatalog: List<BrandEntry> = listOf(
        BrandEntry(
            id = "bdv",
            displayName = "Banco de Venezuela",
            logoResName = "logo_bdv",
            fallbackCategory = ExpenseCategory.MERCADO,
            aliases = listOf("bdv", "banco de venezuela", "bdvapp", "bdv app")
        ),
        BrandEntry(
            id = "triunfobet",
            displayName = "TriunfoBet",
            logoResName = "logo_triunfobet",
            fallbackCategory = ExpenseCategory.COMIDA,
            aliases = listOf("triunfobet", "triunfo bet", "parley", "parleys", "parlay", "parlays")
        ),
        BrandEntry(
            id = "usdt",
            displayName = "USDT",
            logoResName = "logo_usdt",
            fallbackCategory = ExpenseCategory.MERCADO,
            aliases = listOf("usdt", "tether")
        ),
        BrandEntry(
            id = "farmatodo",
            displayName = "Farmatodo",
            logoResName = "logo_farmatodo",
            fallbackCategory = ExpenseCategory.FARMACIA,
            aliases = listOf("farmatodo")
        ),
        BrandEntry(
            id = "farmago",
            displayName = "Farmago",
            logoResName = "logo_farmago",
            fallbackCategory = ExpenseCategory.FARMACIA,
            aliases = listOf("farmago", "farma go")
        ),
        BrandEntry(
            id = "locatel",
            displayName = "Locatel",
            logoResName = "logo_locatel",
            fallbackCategory = ExpenseCategory.FARMACIA,
            aliases = listOf("locatel")
        ),
        BrandEntry(
            id = "farmacias_saas",
            displayName = "Farmacias SAAS",
            logoResName = "logo_farmacias_saas",
            fallbackCategory = ExpenseCategory.FARMACIA,
            aliases = listOf("farmacias saas", "farmacia saas", "saas")
        ),
        BrandEntry(
            id = "makro",
            displayName = "Makro",
            logoResName = "logo_makro",
            fallbackCategory = ExpenseCategory.MERCADO,
            aliases = listOf("makro")
        ),
        BrandEntry(
            id = "garzon",
            displayName = "Garzón",
            logoResName = "logo_garzon",
            fallbackCategory = ExpenseCategory.MERCADO,
            aliases = listOf("garzon", "hipermercado garzon", "supermercado garzon")
        ),
        BrandEntry(
            id = "central_madeirense",
            displayName = "Central Madeirense",
            logoResName = "logo_central_madeirense",
            fallbackCategory = ExpenseCategory.MERCADO,
            aliases = listOf("central madeirense", "madeirense")
        ),
        BrandEntry(
            id = "excelsior_gama",
            displayName = "Excelsior Gama",
            logoResName = "logo_excelsior_gama",
            fallbackCategory = ExpenseCategory.MERCADO,
            aliases = listOf(
                "excelsior gama",
                "excelsior",
                "supermercado gama",
                "gama express",
                "gama plus",
                "gama market",
                "mercado gama"
            )
        ),
        BrandEntry(
            id = "forum",
            displayName = "Forum",
            logoResName = "logo_forum",
            fallbackCategory = ExpenseCategory.MERCADO,
            aliases = listOf(
                "supermercado forum",
                "forum supermercado",
                "forum supermayorista",
                "supermayorista forum",
                "hipermercado forum",
                "mercado forum",
                "forum market",
                "compra en forum",
                "compras en forum",
                "en forum"
            )
        ),
        BrandEntry(
            id = "traki",
            displayName = "Traki",
            logoResName = "logo_traki",
            fallbackCategory = ExpenseCategory.ROPA,
            aliases = listOf("traki")
        ),
        BrandEntry(
            id = "daka",
            displayName = "Daka",
            logoResName = "logo_daka",
            fallbackCategory = ExpenseCategory.VIVIENDA,
            aliases = listOf("daka", "tiendas daka")
        ),
        BrandEntry(
            id = "arturos",
            displayName = "Arturo's",
            logoResName = "logo_arturos",
            fallbackCategory = ExpenseCategory.COMIDA,
            aliases = listOf("arturos", "arturo s", "pollo arturos", "pollos arturos")
        ),
        BrandEntry(
            id = "churromania",
            displayName = "Churromania",
            logoResName = "logo_churromania",
            fallbackCategory = ExpenseCategory.COMIDA,
            aliases = listOf("churromania", "churro mania")
        ),
        BrandEntry(
            id = "kfc",
            displayName = "KFC",
            logoResName = "logo_kfc",
            fallbackCategory = ExpenseCategory.COMIDA,
            aliases = listOf("kfc", "fkc", "kentucky fried chicken")
        ),
        BrandEntry(
            id = "mcdonalds",
            displayName = "McDonald's",
            logoResName = "logo_mcdonalds",
            fallbackCategory = ExpenseCategory.HAMBURGUESA,
            aliases = listOf("mcdonalds", "mcdonald s", "mc donalds", "mc donald", "mcdonald")
        ),
        BrandEntry(
            id = "burger_king",
            displayName = "Burger King",
            logoResName = "logo_burger_king",
            fallbackCategory = ExpenseCategory.HAMBURGUESA,
            aliases = listOf("burger king", "burgerking")
        ),
        BrandEntry(
            id = "subway",
            displayName = "Subway",
            logoResName = "logo_subway",
            fallbackCategory = ExpenseCategory.COMIDA,
            aliases = listOf("subway")
        ),
        BrandEntry(
            id = "tio_rico",
            displayName = "Tío Rico",
            logoResName = "logo_tio_rico",
            fallbackCategory = ExpenseCategory.HELADO,
            aliases = listOf("tio rico", "helados tio rico")
        ),
        BrandEntry(
            id = "efe",
            displayName = "EFE",
            logoResName = "logo_efe",
            fallbackCategory = ExpenseCategory.HELADO,
            aliases = listOf(
                "helados efe",
                "helado efe",
                "heladeria efe",
                "productos efe",
                "paleta efe",
                "paletas efe",
                "barquilla efe",
                "torta efe",
                "torta helada efe"
            )
        ),
        BrandEntry(
            id = "yummy",
            displayName = "Yummy",
            logoResName = "logo_yummy",
            fallbackCategory = ExpenseCategory.TAXI,
            aliases = listOf("yummy", "yummy rides", "yummy venezuela")
        ),
        BrandEntry(
            id = "ridery",
            displayName = "Ridery",
            logoResName = "logo_ridery",
            fallbackCategory = ExpenseCategory.TAXI,
            aliases = listOf("ridery")
        ),
        BrandEntry(
            id = "yango",
            displayName = "Yango",
            logoResName = "logo_yango",
            fallbackCategory = ExpenseCategory.TAXI,
            aliases = listOf("yango")
        ),
        BrandEntry(
            id = "cashea",
            displayName = "Cashea",
            logoResName = "logo_cashea",
            fallbackCategory = ExpenseCategory.MERCADO,
            aliases = listOf("cashea", "cachea")
        ),
        BrandEntry(
            id = "pedidosya",
            displayName = "PedidosYa",
            logoResName = "logo_pedidosya",
            fallbackCategory = ExpenseCategory.COMIDA,
            aliases = listOf("pedidosya", "pedidos ya")
        ),
        BrandEntry(
            id = "movistar",
            displayName = "Movistar",
            logoResName = "logo_movistar",
            fallbackCategory = ExpenseCategory.TELEFONO,
            aliases = listOf("movistar")
        ),
        BrandEntry(
            id = "digitel",
            displayName = "Digitel",
            logoResName = "logo_digitel",
            fallbackCategory = ExpenseCategory.TELEFONO,
            aliases = listOf("digitel")
        ),
        BrandEntry(
            id = "movilnet",
            displayName = "Movilnet",
            logoResName = "logo_movilnet",
            fallbackCategory = ExpenseCategory.TELEFONO,
            aliases = listOf("movilnet")
        ),
        BrandEntry(
            id = "inter",
            displayName = "Inter",
            logoResName = "logo_inter",
            fallbackCategory = ExpenseCategory.INTERNET,
            aliases = listOf(
                "intercable",
                "inter internet",
                "internet inter",
                "inter fibra",
                "fibra inter",
                "servicio inter",
                "factura inter",
                "pago inter",
                "plan inter",
                "recibo inter",
                "cable inter",
                "tv inter"
            )
        ),
        BrandEntry(
            id = "cantv",
            displayName = "Cantv",
            logoResName = "logo_cantv",
            fallbackCategory = ExpenseCategory.INTERNET,
            aliases = listOf("cantv", "aba cantv", "cantv aba")
        ),
        BrandEntry(
            id = "netflix",
            displayName = "Netflix",
            logoResName = "logo_netflix",
            fallbackCategory = ExpenseCategory.INTERNET,
            aliases = listOf("netflix")
        ),
        BrandEntry(
            id = "spotify",
            displayName = "Spotify",
            logoResName = "logo_spotify",
            fallbackCategory = ExpenseCategory.INTERNET,
            aliases = listOf("spotify")
        ),
        BrandEntry(
            id = "youtube",
            displayName = "YouTube",
            logoResName = "logo_youtube",
            fallbackCategory = ExpenseCategory.INTERNET,
            aliases = listOf("youtube", "you tube", "youtube premium", "youtube music")
        )
    )

    val categoryCatalog: List<CategoryEntry> = listOf(
        CategoryEntry(
            category = ExpenseCategory.HAMBURGUESA,
            aliases = listOf(
                "hamburguesa",
                "hamburguesas",
                "hambuguesa",
                "hambuguesas",
                "burger",
                "burgers",
                "cheeseburger"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.PIZZA,
            aliases = listOf("pizza", "pizzas", "pizzeria")
        ),
        CategoryEntry(
            category = ExpenseCategory.COMIDA,
            aliases = listOf(
                "comida",
                "almuerzo",
                "cena",
                "desayuno",
                "arepa",
                "arepas",
                "empanada",
                "empanadas",
                "pollo",
                "perro caliente",
                "perros calientes",
                "sushi",
                "restaurante",
                "restaurant",
                "pasta",
                "pepito",
                "cachapa",
                "tequeno",
                "tequenos",
                "merienda",
                "churro",
                "churros",
                "comida rapida"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.HELADO,
            aliases = listOf(
                "helado",
                "helados",
                "heladeria",
                "barquilla",
                "barquillas",
                "paleta",
                "paletas",
                "sundae",
                "merengada"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.CAFE,
            aliases = listOf(
                "cafe",
                "cafes",
                "cafeteria",
                "espresso",
                "capuchino",
                "cappuccino",
                "latte",
                "guayoyo"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.PANADERIA,
            aliases = listOf(
                "panaderia",
                "pan",
                "panes",
                "cachito",
                "cachitos",
                "croissant",
                "torta",
                "pasteleria",
                "pastelito",
                "pastelitos",
                "golfeado",
                "golfeados"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.MERCADO,
            aliases = listOf(
                "mercado",
                "supermercado",
                "hipermercado",
                "abasto",
                "bodegon",
                "bodega",
                "viveres",
                "despensa",
                "charcuteria",
                "carniceria",
                "fruteria",
                "verduras",
                "frutas"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.FARMACIA,
            aliases = listOf(
                "farmacia",
                "farmacias",
                "medicina",
                "medicinas",
                "medicamento",
                "medicamentos",
                "remedio",
                "remedios",
                "pastillas",
                "jarabe",
                "vitaminas",
                "botica"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.ROPA,
            aliases = listOf(
                "ropa",
                "camisa",
                "camisas",
                "franela",
                "franelas",
                "pantalon",
                "pantalones",
                "jean",
                "jeans",
                "zapato",
                "zapatos",
                "calzado",
                "tenis",
                "vestido",
                "chaqueta",
                "sueter",
                "medias",
                "zapateria"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.GASOLINA,
            aliases = listOf(
                "gasolina",
                "combustible",
                "estacion de servicio",
                "bomba de gasolina",
                "gasoil",
                "diesel"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.TAXI,
            aliases = listOf(
                "taxi",
                "taxis",
                "mototaxi",
                "moto taxi",
                "uber",
                "carrera"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.AUTOBUS,
            aliases = listOf(
                "autobus",
                "autobuses",
                "bus",
                "buseta",
                "camioneta",
                "pasaje",
                "transporte",
                "metro",
                "metrobus",
                "colectivo"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.TELEFONO,
            aliases = listOf(
                "telefono",
                "telefonos",
                "celular",
                "recarga",
                "plan movil",
                "datos moviles",
                "plan de datos",
                "telefonia"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.INTERNET,
            aliases = listOf(
                "internet",
                "wifi",
                "wi fi",
                "fibra",
                "fibra optica",
                "banda ancha",
                "router",
                "modem"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.ELECTRICIDAD,
            aliases = listOf(
                "electricidad",
                "luz",
                "corpoelec",
                "energia electrica",
                "recibo de luz",
                "factura electrica"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.AGUA,
            aliases = listOf(
                "agua",
                "hidrocapital",
                "hidrolago",
                "hidrocentro",
                "botellon",
                "botellones",
                "agua potable",
                "cisterna",
                "recibo de agua"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.VIVIENDA,
            aliases = listOf(
                "vivienda",
                "alquiler",
                "renta",
                "condominio",
                "arrendamiento",
                "apartamento",
                "habitacion",
                "hipoteca",
                "gas domestico",
                "bombona"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.SALUD,
            aliases = listOf(
                "salud",
                "medico",
                "medica",
                "doctor",
                "doctora",
                "consulta",
                "consulta medica",
                "clinica",
                "hospital",
                "laboratorio",
                "examen",
                "examenes",
                "odontologo",
                "dentista",
                "seguro medico",
                "terapia"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.ESTUDIOS,
            aliases = listOf(
                "estudios",
                "estudio",
                "universidad",
                "colegio",
                "escuela",
                "curso",
                "cursos",
                "matricula",
                "libro",
                "libros",
                "cuaderno",
                "cuadernos",
                "utiles",
                "clases",
                "academia",
                "taller"
            )
        ),
        CategoryEntry(
            category = ExpenseCategory.GIMNASIO,
            aliases = listOf(
                "gimnasio",
                "gym",
                "entrenamiento",
                "pesas",
                "crossfit",
                "pilates",
                "yoga",
                "entrenador"
            )
        )
    )

    private data class CompiledRule<T>(
        val item: T,
        val catalogOrder: Int,
        val aliasTokenLists: List<List<String>>
    )

    private val compiledBrands: List<CompiledRule<BrandEntry>> = brandCatalog.mapIndexed { idx, brand ->
        CompiledRule(
            item = brand,
            catalogOrder = idx,
            aliasTokenLists = brand.aliases.map(::tokenize).filter { it.isNotEmpty() }
        )
    }

    private val compiledCategories: List<CompiledRule<ExpenseCategory>> = categoryCatalog.mapIndexed { idx, entry ->
        CompiledRule(
            item = entry.category,
            catalogOrder = idx,
            aliasTokenLists = entry.aliases.map(::tokenize).filter { it.isNotEmpty() }
        )
    }

    private val compiledBdvRules: List<CompiledRule<BrandEntry>> =
        compiledBrands.filter { it.item.id == "bdv" }

    fun normalize(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
        val withoutDiacritics = DIACRITICS_REGEX.replace(decomposed, "")
        val lower = withoutDiacritics.lowercase(Locale.ROOT)
        val withoutApostrophes = APOSTROPHES_REGEX.replace(lower, "")
        return NON_ALPHANUMERIC_REGEX.replace(withoutApostrophes, " ").trim()
    }

    fun tokenize(raw: String): List<String> {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) return emptyList()
        return normalized.split(' ').filter { it.isNotEmpty() }
    }

    fun classifyBrandOnly(description: String): BrandEntry? {
        val tokens = tokenize(description)
        if (tokens.isEmpty()) return null
        findFirstMatch(tokens, compiledBdvRules)?.let { return it }
        return findFirstMatch(tokens, compiledBrands)
    }

    fun classify(description: String): ExpenseIconMatch {
        val tokens = tokenize(description)
        if (tokens.isEmpty()) return ExpenseIconMatch.Generic

        findFirstMatch(tokens, compiledBdvRules)?.let { bdv ->
            return ExpenseIconMatch.Brand(bdv)
        }

        findFirstMatch(tokens, compiledBrands)?.let { brand ->
            return ExpenseIconMatch.Brand(brand)
        }

        findFirstMatch(tokens, compiledCategories)?.let { category ->
            return ExpenseIconMatch.Category(category)
        }

        return ExpenseIconMatch.Generic
    }

    private fun <T> findFirstMatch(
        textTokens: List<String>,
        rules: List<CompiledRule<T>>
    ): T? {
        var bestItem: T? = null
        var bestStartIndex = Int.MAX_VALUE
        var bestAliasLength = -1
        var bestCatalogOrder = Int.MAX_VALUE

        for (rule in rules) {
            for (aliasTokens in rule.aliasTokenLists) {
                val startIdx = indexOfTokenSequence(textTokens, aliasTokens)
                if (startIdx >= 0) {
                    val isBetter = when {
                        startIdx < bestStartIndex -> true
                        startIdx == bestStartIndex && aliasTokens.size > bestAliasLength -> true
                        startIdx == bestStartIndex && aliasTokens.size == bestAliasLength && rule.catalogOrder < bestCatalogOrder -> true
                        else -> false
                    }
                    if (isBetter) {
                        bestItem = rule.item
                        bestStartIndex = startIdx
                        bestAliasLength = aliasTokens.size
                        bestCatalogOrder = rule.catalogOrder
                    }
                }
            }
        }
        return bestItem
    }

    private fun indexOfTokenSequence(haystack: List<String>, needle: List<String>): Int {
        if (needle.isEmpty() || needle.size > haystack.size) return -1
        val lastStart = haystack.size - needle.size
        outer@ for (start in 0..lastStart) {
            for (offset in needle.indices) {
                if (haystack[start + offset] != needle[offset]) {
                    continue@outer
                }
            }
            return start
        }
        return -1
    }
}

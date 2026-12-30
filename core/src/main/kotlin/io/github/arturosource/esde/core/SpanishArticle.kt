package io.github.arturosource.esde.core

/**
 * The article of a Spanish noun: "la casa", "el agua" (feminine), "las gafas", "el/la guardaespaldas".
 * Proper names have none: "Asia", "Austria".
 */
internal fun spanishArticle(word: String, gender: Gender): String {
    val first = word.substringBefore(' ').substringBefore('-')
    if (first.isEmpty() || first[0].isUpperCase()) return ""
    val plural = isPlural(word, first, gender)
    return gender.code.mapNotNull {
        when (it) {
            'm' -> if (plural) "los" else "el"
            'f' -> if (plural) "las" else if (startsWithStressedA(word, first)) "el" else "la"
            else -> null
        }
    }.distinct().joinToString("/")
}

/**
 * Feminine nouns that start with a stressed "a" take "el": "el agua", "el hacha", but "la harina".
 * Spanish spelling always tells which syllable is stressed, so no list of words is needed, only the exceptions.
 */
private fun startsWithStressedA(word: String, first: String): Boolean {
    if (first in KEEPS_LA || word.startsWith("alta ")) return false // an adjective does not count: "la alta mar"
    val start = first.removePrefix("h")
    if (start.startsWith('á')) return true
    if (!start.startsWith('a') || first.any { it in "áéíóú" }) return false
    return when (syllables(first)) {
        1 -> true
        2 -> first.last() in "aeiouns"
        else -> false
    }
}

/** Vowel groups, where two strong vowels in a row are two syllables: "au-ra" but "a-é-re-o". */
private fun syllables(word: String): Int {
    var count = 0
    var previous = ' '
    for (c in word.replace(SILENT_U, "$1").replace(SILENT_H, "")) {
        if (c in VOWELS && (previous !in VOWELS || (c in STRONG && previous in STRONG))) count++
        previous = c
    }
    return count
}

private fun isPlural(word: String, first: String, gender: Gender): Boolean = when (gender.code) {
    "f" -> (first.endsWith("as") && first !in SINGULAR_AS) || first in FEMININE_PLURALS
    "m" -> first in MASCULINE_PLURALS || word == "dos puntos"
    else -> false // "el/la guardaespaldas"
}

private const val VOWELS = "aeiouáéíóúü"
private const val STRONG = "aeoáéíóú"
private val SILENT_U = Regex("([gq])u(?=[eiéí])")
private val SILENT_H = Regex("(?<=[aeiouáéíóú])h(?=[aeiouáéíóú])")

private fun words(text: String) = text.trim().split(Regex("\\s+")).toSet()

/** Names of letters, words that can refer to a woman, and foreign words. */
private val KEEPS_LA = words("a hache alfa ale app abue ácrata amish amo árabe árbitra árbitro asno au ayo habbo")

/** Compounds of a verb and a plural. */
private val SINGULAR_AS = words("apagavelas calientabraguetas lanzabengalas matacandelas portalámparas tragamonedas tragaperras")

/** Headwords that are plural. The ending is not enough: compare "la crisis", "el paraguas" and "el caos". */
private val FEMININE_PLURALS = words(
    """
    capitulaciones clases conclusiones efemérides elecciones facciones facilidades fauces flores heces hemorroides
    instalaciones llares mates navidades partes raíces redes relaciones testimoniales vacaciones variedades varietés
    """,
)
private val MASCULINE_PLURALS = words(
    """
    abarrotes achares actinopterigios alicates altibajos ambages anales añicos años antecedentes anteojos arreos asuntos
    audífonos auriculares auspicios autos bártulos bastos bentos bienes binoculares blanquitos bolos calzoncillos calzones
    cascos castillos celos chinos comicios corazones correos cuadritos cuartos cuidados daños dardos datos deberes derechos
    desechos días diamantes dimes efectos enseres escaques espejuelos esponsales fastos fuegos fundillos
    gajes gallitos gastos gayumbos gemelos genitales gregüescos grillos huesos huevos idus ingresos labios
    lentes loquios macarrones macrodatos mahones maitines malabares malos medios metadatos modales muebles ñoquis octavos
    pantalones pantaloncillos pasos pertrechos pies polvos preliminares primeros principios prismáticos propóleos puntos
    quevedos ravioles recursos restos rudimentos saltos saludos tantos tejanos tórtolos trámites trapos tréboles treintas
    víveres yines
    """,
)

package io.github.arturosource.esde.core

/** The dictionary stores the labels of a sense in Spanish; see tools/dictionary/labels.py. */
fun senseLabel(label: String, language: String): String = if (language == "de") German[label] ?: label else label

/** Labels that are the same in both languages. */
internal val SameInGerman = setOf(
    "Chile", "Costa Rica", "Ecuador", "El Salvador", "Extremadura", "Guatemala", "Honduras", "León", "Murcia",
    "Navarra", "Nicaragua", "Paraguay", "Puerto Rico", "Río de la Plata", "Salamanca", "Uruguay", "Venezuela",
    "pronominal", "regional",
)

internal val German = mapOf(
    "+ acusativo" to "+ Akkusativ", "+ dativo" to "+ Dativ", "+ genitivo" to "+ Genitiv", "Alemania" to "Deutschland",
    "América" to "Amerika", "Andalucía" to "Andalusien", "Aragón" to "Aragonien", "Argentina" to "Argentinien",
    "Asturias" to "Asturien", "Austria" to "Österreich", "Baviera" to "Bayern", "Bolivia" to "Bolivien",
    "Canarias" to "Kanaren", "Cantabria" to "Kantabrien", "Centroamérica" to "Mittelamerika", "Colombia" to "Kolumbien",
    "Cuba" to "Kuba", "España" to "Spanien", "Filipinas" to "Philippinen", "Latinoamérica" to "Lateinamerika",
    "México" to "Mexiko", "Panamá" to "Panama", "Perú" to "Peru", "Rep. Dominicana" to "Dom. Republik",
    "Suiza" to "Schweiz", "abreviatura" to "Abkürzung", "agricultura" to "Landwirtschaft", "ajedrez" to "Schach",
    "alimentación" to "Lebensmittel", "anatomía" to "Anatomie", "anticuado" to "veraltend", "argot" to "Slang",
    "arquitectura" to "Architektur", "arte" to "Kunst", "astrología" to "Astrologie", "astronomía" to "Astronomie",
    "auxiliar" to "Hilfsverb", "aviación" to "Luftfahrt", "biología" to "Biologie", "botánica" to "Botanik",
    "caza" to "Jagd", "cine" to "Film", "cocina" to "Küche", "coloquial" to "umgangssprachlich", "comercio" to "Handel",
    "copulativo" to "Kopula", "culto" to "bildungssprachlich", "deporte" to "Sport", "derecho" to "Recht",
    "despectivo" to "abwertend", "desusado" to "veraltet", "economía" to "Wirtschaft", "electrónica" to "Elektronik",
    "eufemismo" to "Euphemismus", "figurado" to "übertragen", "filosofía" to "Philosophie", "finanzas" to "Finanzen",
    "forma corta" to "Kurzform", "formal" to "förmlich", "fotografía" to "Fotografie", "física" to "Physik",
    "gastronomía" to "Gastronomie", "geografía" to "Geografie", "geología" to "Geologie", "geometría" to "Geometrie",
    "gramática" to "Grammatik", "grosero" to "derb", "histórico" to "historisch", "humorístico" to "scherzhaft",
    "impersonal" to "unpersönlich", "imprenta" to "Druckwesen", "infantil" to "Kindersprache",
    "informática" to "Informatik", "ingeniería" to "Technik", "inseparable" to "untrennbar", "internet" to "Internet",
    "intransitivo" to "intransitiv", "irónico" to "ironisch", "jerga" to "Jargon", "juegos" to "Spiele",
    "lingüística" to "Linguistik", "literario" to "literarisch", "lunfardo" to "Lunfardo",
    "matemáticas" to "Mathematik", "medicina" to "Medizin", "militar" to "Militär", "minería" to "Bergbau",
    "música" to "Musik", "naipes" to "Kartenspiele", "neologismo" to "Neologismus",
    "normalmente en plural" to "meist Plural", "norte de Alemania" to "Norddeutschland", "náutica" to "Seefahrt",
    "ofensivo" to "beleidigend", "poco usado" to "selten", "política" to "Politik", "poético" to "dichterisch",
    "psicología" to "Psychologie", "química" to "Chemie", "reflexivo" to "reflexiv", "religión" to "Religion",
    "ropa" to "Kleidung", "separable" to "trennbar", "sin plural" to "ohne Plural", "solo plural" to "nur Plural",
    "sur de Alemania" to "Süddeutschland", "teatro" to "Theater", "tecnología" to "Technik",
    "transitivo" to "transitiv", "tráfico" to "Verkehr", "vehículos" to "Fahrzeuge", "vulgar" to "vulgär",
    "zoología" to "Zoologie",
)

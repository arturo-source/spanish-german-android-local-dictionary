"""Wiktionary sense tags -> short Spanish labels shown next to a sense. Unlisted tags are dropped."""

LATAM = {
    "America", "Latin-America", "Central-America", "South-America", "Rioplatense", "Lunfardo", "Argentina", "Bolivia",
    "Chile", "Colombia", "Costa-Rica", "Cuba", "Dominican-Republic", "Ecuador", "El-Salvador", "Guatemala",
    "Honduras", "Mexico", "Nicaragua", "Panama", "Paraguay", "Peru", "Puerto-Rico", "Uruguay", "Venezuela",
    "Caribbean", "Chiloé", "US",
}

LABELS = {
    # register
    "colloquial": "coloquial", "informal": "coloquial", "casual": "coloquial", "familiar": "coloquial",
    "slang": "argot", "jargon": "jerga", "vulgar": "vulgar", "derogatory": "despectivo", "pejorative": "despectivo",
    "offensive": "ofensivo", "impolite": "grosero", "formal": "formal", "gehoben": "culto", "literary": "literario",
    "poetic": "poético", "figurative": "figurado", "figuratively": "figurado", "humorous": "humorístico",
    "jocular": "humorístico", "ironic": "irónico", "euphemism": "eufemismo", "euphemistic": "eufemismo",
    "childish": "infantil", "rare": "poco usado", "uncommon": "poco usado", "outdated": "anticuado",
    "dated": "anticuado", "archaic": "anticuado", "obsolete": "desusado", "historical": "histórico",
    "neologism": "neologismo", "academic": "culto", "bildungsspr.": "culto", "abbreviation": "abreviatura",
    "short-form": "forma corta",
    # grammar
    "transitive": "transitivo", "intransitive": "intransitivo", "reflexive": "reflexivo", "pronominal": "pronominal",
    "impersonal": "impersonal", "auxiliary": "auxiliar", "auxiliary verb": "auxiliar", "copulative": "copulativo",
    "plural-only": "solo plural", "no-plural": "sin plural", "plural-normally": "normalmente en plural",
    "separable": "separable", "inseparable": "inseparable", "with-dative": "+ dativo", "with-accusative": "+ acusativo",
    "with-genitive": "+ genitivo",
    # regions
    "Spain": "España", "Andalusia": "Andalucía", "Aragon": "Aragón", "Canaries": "Canarias", "Asturias": "Asturias",
    "Salamanca": "Salamanca", "León": "León", "Murcia": "Murcia", "Cantabria": "Cantabria", "Navarra": "Navarra",
    "Extremadura": "Extremadura", "America": "América", "Latin-America": "Latinoamérica",
    "Central-America": "Centroamérica", "Rioplatense": "Río de la Plata", "Lunfardo": "lunfardo",
    "Argentina": "Argentina", "Bolivia": "Bolivia", "Chile": "Chile", "Colombia": "Colombia",
    "Costa-Rica": "Costa Rica", "Cuba": "Cuba", "Dominican-Republic": "Rep. Dominicana", "Ecuador": "Ecuador",
    "El-Salvador": "El Salvador", "Guatemala": "Guatemala", "Honduras": "Honduras", "Mexico": "México",
    "Nicaragua": "Nicaragua", "Panama": "Panamá", "Paraguay": "Paraguay", "Peru": "Perú",
    "Puerto-Rico": "Puerto Rico", "Uruguay": "Uruguay", "Venezuela": "Venezuela", "Philippines": "Filipinas",
    "Austrian German": "Austria", "Austria": "Austria", "Swiss Standard German": "Suiza", "Switzerland": "Suiza",
    "Germany": "Alemania", "North German": "norte de Alemania", "South German": "sur de Alemania",
    "South-German": "sur de Alemania", "Süddeutschland": "sur de Alemania", "Bavarian": "Baviera",
    "bayrisch": "Baviera", "Bayern": "Baviera", "regional": "regional",
    # subject fields
    "anatomy": "anatomía", "medicine": "medicina", "biology": "biología", "botany": "botánica", "zoology": "zoología",
    "chemistry": "química", "physics": "física", "mathematics": "matemáticas", "geometry": "geometría",
    "astronomy": "astronomía", "astrology": "astrología", "geography": "geografía", "geology": "geología",
    "law": "derecho", "Rechtswesen": "derecho", "Rechtssprache": "derecho", "Derecho": "derecho",
    "economics": "economía", "economy": "economía", "finance": "finanzas", "business": "comercio",
    "politics": "política", "Política": "política", "military": "militar", "Militärwesen": "militar",
    "nautical": "náutica", "Seemannssprache": "náutica", "Schifffahrt": "náutica", "sports": "deporte",
    "sport": "deporte", "chess": "ajedrez", "Schach": "ajedrez", "games": "juegos", "card-games": "naipes",
    "music": "música", "Musik": "música", "art": "arte", "architecture": "arquitectura", "theater": "teatro",
    "Theater": "teatro", "film": "cine", "Cine": "cine", "photography": "fotografía", "religion": "religión",
    "computing": "informática", "EDV": "informática", "Internet": "internet", "technology": "tecnología",
    "engineering": "ingeniería", "electronics": "electrónica", "linguistics": "lingüística",
    "Sprachwissenschaft": "lingüística", "grammar": "gramática", "philosophy": "filosofía",
    "psychology": "psicología", "cooking": "cocina", "food": "alimentación", "gastronomy": "gastronomía",
    "Gastronomía": "gastronomía", "vehicles": "vehículos", "agriculture": "agricultura", "hunting": "caza",
    "Jägersprache": "caza", "Vestimenta": "ropa", "clothing": "ropa", "Bergbau": "minería", "printing": "imprenta",
    "Druckwesen": "imprenta", "Luftfahrt": "aviación", "aeronautics": "aviación", "Verkehr": "tráfico",
}


def labels(tags):
    out = []
    for t in tags:
        label = LABELS.get(t)
        if label and label not in out:
            out.append(label)
    return out[:4]


def region(tag_lists):
    """'e' if the main use of a word is marked as Spain, 'a' if it is only used in America, else ''."""
    marks = []
    for tags in tag_lists[:4]:
        tags = set(tags)
        marks.append("e" if "Spain" in tags else "a" if tags & LATAM else "")
    if marks and marks[0] == "a" and "" not in marks[:2] and "e" not in marks:
        return "a"
    if marks and marks[0] == "e":
        return "e"
    return ""


# American word -> its equivalent in Spain. When both are candidate translations of the same German
# word, the one used in Spain goes first and the other is labelled "Am.".
SPAIN_FIRST = {
    "papa": "patata", "computadora": "ordenador", "computador": "ordenador", "celular": "móvil",
    "teléfono celular": "teléfono móvil", "jugo": "zumo", "carro": "coche", "auto": "coche", "durazno": "melocotón",
    "frijol": "judía", "poroto": "judía", "arveja": "guisante", "chícharo": "guisante", "maní": "cacahuete",
    "cacahuate": "cacahuete", "palta": "aguacate", "banano": "plátano", "ananá": "piña", "ananás": "piña",
    "frutilla": "fresa", "damasco": "albaricoque", "chabacano": "albaricoque", "betabel": "remolacha",
    "ají": "guindilla", "camarón": "gamba", "elote": "maíz", "choclo": "maíz", "lentes": "gafas", "anteojos": "gafas",
    "manejar": "conducir", "enojarse": "enfadarse", "enojado": "enfadado", "enojar": "enfadar", "enojo": "enfado",
    "apurarse": "darse prisa", "departamento": "piso", "apartamento": "piso", "elevador": "ascensor",
    "refrigerador": "frigorífico", "refrigeradora": "frigorífico", "heladera": "frigorífico", "refri": "nevera",
    "estampilla": "sello", "alberca": "piscina", "pileta": "piscina", "llanta": "neumático", "cajuela": "maletero",
    "baúl": "maletero", "gasolinera": "gasolinera", "bencinera": "gasolinera", "banqueta": "acera",
    "vereda": "acera", "andén": "andén", "boleto": "billete", "pasto": "césped", "grama": "césped", "saco": "chaqueta",
    "chamarra": "chaqueta", "campera": "chaqueta", "suéter": "jersey", "pulóver": "jersey", "medias": "calcetines",
    "aretes": "pendientes", "arete": "pendiente", "aro": "pendiente", "pollera": "falda", "piyama": "pijama",
    "plomero": "fontanero", "gasfitero": "fontanero", "mesero": "camarero", "mozo": "camarero",
    "contador": "contable", "video": "vídeo", "jalar": "tirar", "platicar": "charlar", "botar": "tirar",
    "chofer": "chófer", "cobija": "manta", "frazada": "manta", "lapicera": "bolígrafo", "birome": "bolígrafo",
    "pluma": "bolígrafo", "engrapadora": "grapadora", "durex": "celo", "regadera": "ducha", "excusado": "váter",
    "recámara": "dormitorio", "clóset": "armario", "licuadora": "batidora", "popote": "pajita", "sorbete": "pajita",
    "camión": "camión", "colectivo": "autobús", "ómnibus": "autobús", "guagua": "autobús", "subte": "metro",
    "mamadera": "biberón", "rentar": "alquilar", "renta": "alquiler", "costo": "coste", "zapatilla": "zapatilla",
}
SPAIN_FIRST = {k: v for k, v in SPAIN_FIRST.items() if k != v}

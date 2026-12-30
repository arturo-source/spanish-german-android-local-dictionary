"""Corrects the gender of Spanish nouns.

The Spanish Wiktionary has hundreds of wrong ones ("valentía" is masculine there), so every gender is compared with
the English Wiktionary, the genders noted in translations and the ending of the word.
"""
import collections
import re

FEMININE = re.compile(r"(a|as|ía|[csgx]ión|[csgx]iones|zón|dad|dades|tad|tud|umbre|[oi]sis|itis|ez)$")
MASCULINE = re.compile(r"([^aeiou]ma|o|os|aje|or|ín|án)$")

# Chosen by hand (without looking each one up in the DLE), for the cases where the rules are wrong or have no evidence.
FIXES = {w: g for g, words in {
    "m": """borratinta calor chimpancé cinco clímax contralto coyote crispamiento cuatro chundachunda dios dos duende
            elefante exterminador gorila ikebana limes mega mol múleo nueve ocho siete skin uno USB vale vuelacerca
            ídolo""",
    "f": """afantasía aguzanieves alegría arcotangente autopartes cortina demo descomunización elecciones externalidad
            facilidades instalaciones llares partes rumazón solfa tablazón varietés yeshivá""",
}.items() for w in words.split()}
FIXES |= dict.fromkeys(("barra de menú", "bata de baño", "falsa conciencia", "rueda de recambio", "rueda de repuesto"), "f")

# Expressions that do not have the gender of their first word: "el boca a boca", "la viva imagen".
OWN_GENDER = set("""
avot melajá|ave martillo|baby tee|boca a boca|brownie rubia|cara a cara|data mart|equis de|face reveal|gana pierde|gigante azul
gigante roja|gota a gota|green card|hasta el gato|hasta los gatos|hoz y martillo|kale borroka|monoamino oxidasa|no ficción
picha brava|piel de sapo|piel fina|pilla pilla
prueba y error|rosa mexicano|rosa palo|sangre y carne|suma y sigue|toma y daca|triple diosa|vis a vis
visual kei|viva estampa|viva imagen|vía crucis
""".strip().replace("\n", "|").split("|"))

# "el/la soldado": the same word for both, although a feminine form exists too.
COMMON = set("cabo canguro emo metomentodo miembro modelo piloto poeta sacerdote sargento soldado testigo".split())


def ending(word):
    """The gender that the ending suggests."""
    return "m" if MASCULINE.search(word) else "f" if FEMININE.search(word) else ""


def has_feminine_form(word, feminine):
    """ "el niño, la niña": the headword itself is only masculine. "el/la cliente" stays."""
    return bool(feminine) and feminine != word and word not in COMMON and bool(
        re.search(r"(o|or|ón|ín|án|és)$", word) or re.search(r"(esa|isa|triz|ina|ína)$", feminine))


def correct_genders(mono, english, translated):
    """Fixes the "g" of the entries in place. [translated]: word -> Counter of the genders noted in translations."""
    own, other = collections.defaultdict(set), collections.defaultdict(set)
    feminine = {}  # niño -> niña
    for entries, genders in ((mono, own), (english, other)):
        for e in entries:
            if e["p"] == "noun":
                genders[e["w"]] |= set(e.get("g", ""))
                form = e.get("f", {}).get("f")
                if form and form != e["w"]:
                    feminine.setdefault(e["w"], form)
    changed = {}
    for e in mono + english:
        g, w = e.get("g", ""), e["w"]
        if e["p"] != "noun" or not g:
            continue
        new = g
        if w in FIXES:
            new = FIXES[w]
        elif g == "mf":
            if has_feminine_form(w, e.get("f", {}).get("f") or feminine.get(w)):
                new = "m"
        elif len(own[w]) == 1 and g in own[w]:  # several genders are usually several meanings: "el cura", "la cura"
            opposite = "f" if g == "m" else "m"
            votes = translated.get(w, {})
            margin = votes.get(opposite, 0) - votes.get(g, 0)
            suggests = ending(w)
            if other.get(w) == {opposite}:
                wrong = margin >= 0 and suggests == opposite or margin >= (1 if not suggests else 2)
            else:
                wrong = not other.get(w) and suggests == opposite and margin > 0
            if wrong:
                new = opposite
        if new != g:
            changed[(w, g)] = new
            e["g"] = new

    # "computación en la nube" has the gender of "computación", unless that noun has several. Plurals are left alone:
    # "patas" is also a masculine noun of its own, but not in "patas de gallo".
    nouns = collections.defaultdict(set)
    for e in mono + english:
        if e["p"] == "noun" and " " not in e["w"]:
            nouns[e["w"]] |= set(e.get("g", ""))
    for e in mono + english:
        g, w = e.get("g", ""), e["w"]
        first = w.split(" ")[0]
        if e["p"] == "noun" and " " in w and g in ("m", "f") and w not in OWN_GENDER and first != "la" and not first.endswith("as"):
            if len(nouns[first]) == 1 and g not in nouns[first]:
                changed[(w, g)] = e["g"] = next(iter(nouns[first]))
    return changed

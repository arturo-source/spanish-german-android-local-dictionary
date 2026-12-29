#!/usr/bin/env python3
"""Stage 1: reduce the raw Wiktionary extracts (several GB) to small, uniform JSONL files.

usage: extract.py <raw dir> <work dir> [name ...]
"""
import collections
import gzip
import json
import multiprocessing
import re
import sys
from pathlib import Path

from normalize import clean

POS = {
    "noun": "noun", "name": "name", "verb": "verb", "adj": "adj", "adv": "adv", "pron": "pron",
    "prep": "prep", "postp": "prep", "circumpos": "prep", "conj": "conj", "intj": "intj", "num": "num",
    "article": "det", "det": "det", "particle": "particle", "phrase": "phrase", "proverb": "phrase",
    "prep_phrase": "phrase", "adv_phrase": "phrase", "contraction": "contraction", "abbrev": "abbrev",
    "prefix": "prefix", "suffix": "suffix",
}
ES_PERSON = {("first-person", "singular"): 0, ("second-person", "singular"): 1, ("third-person", "singular"): 3,
             ("first-person", "plural"): 4, ("second-person", "plural"): 5, ("third-person", "plural"): 6}
DE_PERSON = {("first-person", "singular"): 0, ("second-person", "singular"): 1, ("third-person", "singular"): 2,
             ("first-person", "plural"): 3, ("second-person", "plural"): 4, ("third-person", "plural"): 5}
ES_TENSES = ["pres", "impf", "pret", "fut", "cond", "spres", "simpf", "simpf2", "sfut", "imp"]
DE_TENSES = ["pres", "pret", "k1", "k2", "imp"]
BAD_FORM = re.compile(r"[\[\]{}<>|;/]|^[-–—\s]*$")


def rows(path, lang):
    needle = f'"lang_code": "{lang}"'
    opener = gzip.open if str(path).endswith(".gz") else open
    with opener(path, "rt", encoding="utf-8") as f:
        for line in f:
            if needle in line:
                d = json.loads(line)
                if d.get("lang_code") == lang and d.get("word") and d.get("pos") in POS:
                    yield d


def gender(tags, order="mfn"):
    names = {"m": "masculine", "f": "feminine", "n": "neuter"}
    return "".join(g for g in order if names[g] in tags)


def is_form(d):
    senses = d.get("senses") or []
    return "form-of" in d.get("tags", []) or (
        bool(senses) and all("form_of" in s or "form-of" in s.get("tags", []) for s in senses))


def person(tags, table):
    for (p, n), i in table.items():
        if p in tags and n in tags:
            return i
    return None


def add(slots, tense, idx, size, form, cap=3):
    form = clean(form)
    if not form or BAD_FORM.search(form):
        return
    cell = slots.setdefault(tense, [[] for _ in range(size)])[idx]
    if form not in cell and len(cell) < cap:
        cell.append(form)


ES_REFLEXIVE = re.compile(r"^(me|te|se|nos|os) |[aeií]rse$|ndose$")


def foreign_es(form, word):
    """'me voy' does not belong in the table of 'ir' (the page also has one for 'irse')."""
    return not word.endswith("se") and ES_REFLEXIVE.search(form) is not None


def finish_slots(slots, required):
    if not all(any(slots.get(t, [])) for t in required):
        return None
    return {t: ["/".join(c) for c in cells] for t, cells in slots.items()}


def es_verb_en(d):
    """Spanish conjugation from the English Wiktionary (module generated, very regular)."""
    s = {}
    for f in d.get("forms", []):
        t = set(f.get("tags", []))
        form = f["form"]
        if f.get("source") != "conjugation" or "combined-form" in t or "negative" in t or \
                t & {"table-tags", "inflection-template", "class"} or foreign_es(form, d["word"]):
            continue
        idx = person(t, ES_PERSON)
        if "infinitive" in t:
            if idx is None:
                add(s, "nf", 0, 3, form)
        elif "gerund" in t:
            if idx is None:
                add(s, "nf", 1, 3, form)
        elif "participle" in t:
            if "masculine" in t and "singular" in t:
                add(s, "nf", 2, 3, form)
        elif idx is None:
            continue
        else:
            if "vos-form" in t:
                idx = 2
            if "imperative" in t:
                if idx in (3, 6) and "formal" not in t:
                    continue
                add(s, "imp", idx, 7, form)
            elif "subjunctive" in t:
                tense = "spres" if "present" in t else "sfut" if "future" in t else \
                    "simpf2" if "imperfect-se" in t else "simpf" if "imperfect" in t else None
                if tense:
                    add(s, tense, idx, 7, form)
            elif "indicative" in t:
                for tag, tense in (("present", "pres"), ("imperfect", "impf"), ("preterite", "pret"),
                                   ("future", "fut"), ("conditional", "cond")):
                    if tag in t:
                        add(s, tense, idx, 7, form)
                        break
    return finish_slots(s, ["nf", "pres", "pret"])


def es_verb_mono(d):
    """Spanish conjugation from the Spanish Wiktionary (fallback)."""
    s = {"nf": [[d["word"]], [], []]}
    for f in d.get("forms", []):
        t = set(f.get("tags", []))
        form = f["form"]
        # Compound tenses are generated in the app; 'x' marks non-standard forms.
        if t & {"compound", "pluperfect", "anterior"} or "x" in (f.get("raw_tags") or []):
            continue
        if form.startswith(("haber", "habiendo", "habiéndo")) and " " in form or ("subjunctive" in t and "perfect" in t):
            continue
        if foreign_es(form, d["word"]):
            continue
        if "gerund" in t:
            add(s, "nf", 1, 3, form)
            continue
        if "participle" in t:
            add(s, "nf", 2, 3, form)
            continue
        idx = person(t, ES_PERSON)
        if idx is None:
            continue
        if "vos-form" in t:
            idx = 2
        if "imperative" in t:
            add(s, "imp", idx, 7, form)
        elif "subjunctive" in t:
            if "future" in t:
                add(s, "sfut", idx, 7, form)
            elif "imperfect" in t:
                stem = form.split()[-1]
                second = re.search(r"(se|ses|sen|seis|[áé]semos)$", stem)
                add(s, "simpf2" if second else "simpf", idx, 7, form)
            elif "present" in t:
                add(s, "spres", idx, 7, form)
        elif "conditional" in t:
            add(s, "cond", idx, 7, form)
        elif "indicative" in t:
            tense = "fut" if "future" in t else "impf" if "imperfect" in t else \
                "pret" if "perfect" in t else "pres" if "present" in t else None
            if tense:
                add(s, tense, idx, 7, form)
    return finish_slots(s, ["nf", "pres", "pret"])


def de_verb_en(d):
    s, aux = {}, []
    for f in d.get("forms", []):
        t = set(f.get("tags", []))
        form = f["form"]
        if "auxiliary" in t and form in ("haben", "sein") and form not in aux:
            aux.append(form)
        if f.get("source") != "conjugation" or t & {"multiword-construction", "table-tags", "inflection-template",
                                                    "class", "auxiliary"}:
            continue
        if "subordinate-clause" in t:
            s.setdefault("sub", [[]])[0].append(form)
            continue
        if "infinitive-zu" in t:
            add(s, "nf", 1, 4, form)
        elif "infinitive" in t:
            add(s, "nf", 0, 4, form)
        elif "participle" in t:
            add(s, "nf", 2 if "present" in t else 3, 4, form)
        else:
            idx = person(t, DE_PERSON)
            if idx is None:
                continue
            tense = "imp" if "imperative" in t else "k1" if "subjunctive-i" in t else \
                "k2" if "subjunctive-ii" in t else "pres" if "present" in t else "pret" if "preterite" in t else None
            if tense:
                add(s, tense, idx, 6, form)
    sub = sorted({x for x in s.pop("sub", [[]])[0] if " " not in x})
    out = finish_slots(s, ["nf", "pres", "pret"])
    return (out, aux, sub) if out else (None, aux, [])


DE_PRON = re.compile(r"^(ich|du|er/sie/es|man/es|es|er|sie|wir|ihr)\s+")


def de_verb_mono(d):
    s, aux, sub = {"nf": [[d["word"]], [], [], []]}, [], set()
    for f in d.get("forms", []):
        t = set(f.get("tags", []))
        form = f["form"].rstrip("!").strip()
        if "auxiliary" in t and form in ("haben", "sein"):
            if form not in aux:
                aux.append(form)
            continue
        if "participle-2" in t:
            add(s, "nf", 3, 4, form)
        if not str(f.get("source", "")).startswith("Flexion") or "active" not in t or \
                t & {"perfect", "pluperfect", "future", "future-i", "future-ii", "archaic", "honorific"}:
            continue
        if "infinitive" in t:
            if "extended" in t:
                add(s, "nf", 1, 4, form)
            continue
        if "participle" in t:
            add(s, "nf", 2, 4, form)
            continue
        idx = person(t, DE_PERSON)
        if idx is None:
            continue
        form = DE_PRON.sub("", form)
        if "subordinate-clause" in t:
            if " " not in form:
                sub.add(form)
            continue
        tense = "imp" if "imperative" in t else "k1" if "subjunctive-i" in t else "k2" if "subjunctive-ii" in t else \
            "pres" if "present" in t else "pret" if "past" in t else None
        if tense:
            add(s, tense, idx, 6, form)
    out = finish_slots(s, ["nf", "pres", "pret"])
    return (out, aux, sorted(sub)) if out else (None, aux, [])


CASES = ["nominative", "genitive", "dative", "accusative"]


def de_declension(d):
    cells = [[] for _ in range(8)]
    for f in d.get("forms", []):
        t = set(f.get("tags", []))
        if t & {"weak", "strong", "mixed", "alternative", "variant", "archaic", "obsolete"}:
            continue
        for c, case in enumerate(CASES):
            for n, num in enumerate(("singular", "plural")):
                form = clean(re.sub(r"^(der|die|das|des|dem|den|ein|eine|eines|einem|einen|einer)\s+", "", f["form"]))
                if case in t and num in t and not BAD_FORM.search(form):
                    cell = cells[n * 4 + c]
                    if form not in cell and len(cell) < 3:
                        cell.append(form)
    return ["/".join(c) for c in cells] if any(cells) else None


def de_adjective(d):
    """[comparative, superlative, inflection stem, other inflected forms]"""
    comp = sup = stem = ""
    other = set()
    for f in d.get("forms", []):
        t = set(f.get("tags", []))
        form = clean(f["form"])
        if BAD_FORM.search(form) or t & {"table-tags", "inflection-template"}:
            continue
        if "comparative" in t and f.get("source") != "declension":
            comp = comp or form
        elif "superlative" in t and f.get("source") != "declension":
            sup = sup or form
        elif f.get("source") == "declension":
            word = form.split()[-1]
            other.add(word)
            if not stem and {"feminine", "nominative", "strong", "singular"} <= t and \
                    not t & {"comparative", "superlative"} and word.endswith("e"):
                stem = word[:-1]
    return comp, sup, stem, sorted(other)


def es_ipa(sounds):
    """Prefer the pronunciation of Spain: distinción (θ) and the majority yeísmo."""
    best, best_score = "", -99
    for s in sounds or []:
        ipa = s.get("ipa")
        if not ipa:
            continue
        raw = [x.strip() for r in s.get("raw_tags", []) for x in r.split(",")]
        score = 0
        if "seseante" in raw or "America" in s.get("tags", []):
            score -= 10
        if "no seseante" in raw or "θ" in ipa:
            score += 3
        if "sheísta" in raw or "zheísta" in raw:
            score -= 10
        if "no yeísta" in raw or "ʎ" in ipa:
            score -= 2
        if score > best_score:
            best, best_score = ipa, score
    m = re.match(r"\[[^\]]*\]|/[^/]*/", best)
    return clean(m[0] if m else best)


def first_ipa(sounds):
    return next((clean(s["ipa"]) for s in sounds or [] if s.get("ipa") and "…" not in s["ipa"]), "")


def senses(d, max_examples=3):
    out = []
    for s in d.get("senses", []):
        gl = [clean(g) for g in s.get("glosses", []) if g.strip()]
        if not gl or "form_of" in s:
            continue
        ex = [clean(e["text"]) for e in s.get("examples", []) if 12 <= len(e.get("text", "")) <= 160]
        ex.sort(key=len)
        out.append({"i": str(s.get("sense_index", "")), "d": gl[-1],
                    "t": s.get("tags", []) + s.get("raw_tags", []) + s.get("topics", []), "x": ex[:max_examples]})
    return out


def words(items):
    return [[clean(x["word"]), str(x.get("sense_index", ""))] for x in items or [] if x.get("word")]


def mono(path, lang, target):
    """Entries of the Spanish/German Wiktionary written in their own language."""
    for d in rows(path, lang):
        if is_form(d):
            continue
        e = {"w": clean(d["word"]), "p": POS[d["pos"]], "g": gender(d.get("tags", [])), "s": senses(d)}
        title = d.get("pos_title") or ""
        if lang == "de" and title in ("Nachname", "Vorname", "Straßenname"):
            e["p"] = "name"
        e["ipa"] = es_ipa(d.get("sounds")) if lang == "es" else first_ipa(d.get("sounds"))
        e["tags"] = [t for t in d.get("tags", []) if t not in ("masculine", "feminine", "neuter")]
        tr = [[clean(t["word"]), gender(t.get("tags", [])), str(t.get("sense_index", ""))]
              for t in d.get("translations", []) if t.get("lang_code") == target and t.get("word")]
        if tr:
            e["tr"] = tr
        for k, src in (("syn", "synonyms"), ("ant", "antonyms")):
            if d.get(src):
                e[k] = words(d[src])
        ph = [[clean(x["word"]), clean(x.get("sense") or x.get("note") or "")]
              for src in ("expressions", "idioms", "proverbs") for x in d.get(src, []) if x.get("word")]
        if ph:
            e["ph"] = ph
        if e["p"] == "verb":
            if lang == "es":
                e["v"] = es_verb_mono(d)
            else:
                e["v"], e["aux"], e["sub"] = de_verb_mono(d)
        elif lang == "de" and e["p"] in ("noun", "name"):
            e["decl"] = de_declension(d)
        elif lang == "de" and e["p"] == "adj":
            e["adj"] = de_adjective(d)
        elif lang == "es":
            e["f"] = es_nominal(d)
        yield e


def es_nominal(d):
    out = {}
    for f in d.get("forms", []):
        t = set(f.get("tags", []))
        if t & {"alternative", "obsolete", "archaic", "diminutive", "augmentative", "superlative"} or \
                BAD_FORM.search(f["form"]):
            continue
        k = {frozenset(["plural"]): "pl", frozenset(["feminine"]): "f", frozenset(["feminine", "plural"]): "fpl",
             frozenset(["masculine", "plural"]): "pl", frozenset(["feminine", "singular"]): "f"}.get(frozenset(t))
        if k and k not in out:
            out[k] = clean(f["form"])
    return out


def english(path, lang):
    """Spanish/German entries of the English Wiktionary: conjugations, gender, IPA, regional labels."""
    for d in rows(path, lang):
        if is_form(d):
            continue
        ss = d.get("senses", [])
        g = gender({t for s in ss[:3] for t in s.get("tags", [])})
        head = " ".join(h.get("expansion", "") for h in d.get("head_templates", []))
        m = re.search(r"\b([mfn](?: or [mfn])*)\b", head.replace(d["word"], " ", 1)) if d["pos"] in ("noun", "name") else None
        if m:
            g = "".join(x for x in "mfn" if x in m.group(1).split(" or "))
        e = {"w": clean(d["word"]), "p": POS[d["pos"]], "g": g,
             "ipa": es_ipa(d.get("sounds")) if lang == "es" else first_ipa(d.get("sounds")),
             "st": [s.get("tags", []) for s in ss], "nf": all("alt-of" in s.get("tags", []) for s in ss)}
        if e["p"] == "verb":
            if lang == "es":
                e["v"] = es_verb_en(d)
            else:
                e["v"], e["aux"], e["sub"] = de_verb_en(d)
        elif lang == "de" and e["p"] in ("noun", "name"):
            e["decl"] = de_declension(d)
        elif lang == "de" and e["p"] == "adj":
            e["adj"] = de_adjective(d)
        elif lang == "es":
            e["f"] = es_nominal(d)
        yield e


SKIP_VARIETIES = {"Alemannic-German", "Low-German", "Bavarian", "archaic", "obsolete", "dialectal", "Swabian", "Pennsylvania"}


def pivot(path):
    """Spanish/German translations listed under the same sense of the same English word."""
    for d in rows(path, "en"):
        groups = collections.defaultdict(lambda: {"es": [], "de": []})
        sources = [(None, t) for t in d.get("translations", [])] + \
                  [(i, t) for i, s in enumerate(d.get("senses", [])) for t in s.get("translations", [])]
        for i, t in sources:
            lang = t.get("lang_code")
            if lang not in ("es", "de") or not t.get("word") or SKIP_VARIETIES & set(t.get("tags", [])):
                continue
            item = [clean(t["word"]), gender(t.get("tags", [])), [x for x in t.get("tags", []) if x[:1].isupper()]]
            bucket = groups[(i, t.get("sense", ""))][lang]
            if item not in bucket:
                bucket.append(item)
        for g in groups.values():
            if g["es"] and g["de"]:
                yield {"p": POS[d["pos"]], "es": g["es"], "de": g["de"]}


JOBS = {
    "es_mono": lambda raw: mono(raw / "es-extract.jsonl.gz", "es", "de"),
    "de_mono": lambda raw: mono(raw / "de-extract.jsonl.gz", "de", "es"),
    "es_en": lambda raw: english(raw / "en-es.jsonl", "es"),
    "de_en": lambda raw: english(raw / "en-de.jsonl", "de"),
    "pivot": lambda raw: pivot(raw / "en-en.jsonl"),
}


def run(args):
    name, raw, work = args
    n = 0
    with open(work / f"{name}.jsonl", "w", encoding="utf-8") as out:
        for e in JOBS[name](raw):
            out.write(json.dumps({k: v for k, v in e.items() if v}, ensure_ascii=False) + "\n")
            n += 1
    return name, n


if __name__ == "__main__":
    raw_dir, work_dir = Path(sys.argv[1]), Path(sys.argv[2])
    work_dir.mkdir(parents=True, exist_ok=True)
    names = sys.argv[3:] or list(JOBS)
    with multiprocessing.Pool(4) as pool:
        for result in pool.imap_unordered(run, [(n, raw_dir, work_dir) for n in names]):
            print(*result, flush=True)

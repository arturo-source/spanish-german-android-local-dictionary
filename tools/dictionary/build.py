#!/usr/bin/env python3
"""Stage 2: merge the extracted sources and write the SQLite dictionary used by the app.

usage: build.py <raw dir> <work dir> <output.db>
"""
import bz2
import collections
import hashlib
import json
import math
import re
import sqlite3
import sys
import time
from pathlib import Path

from codec import encode_detail, encode_verb
from extract import DE_TENSES, ES_TENSES
from genders import correct_genders
from labels import LABELS, LATAM, SPAIN_FIRST, labels, region
from normalize import clean, key, umlaut_key

SCHEMA_VERSION = 1
POS_IDS = {"noun": 1, "name": 2, "verb": 3, "adj": 4, "adv": 5, "pron": 6, "prep": 7, "conj": 8, "intj": 9, "num": 10,
           "det": 11, "particle": 12, "phrase": 13, "contraction": 14, "abbrev": 15, "prefix": 16, "suffix": 17,
           "other": 18}
LANG = {"es": 0, "de": 1}
MAX_TRANSLATIONS = 14
MIN_SCORE = 0.9
T0 = time.time()


def log(*a):
    print(f"[{time.time() - T0:5.0f}s]", *a, flush=True)


def load(work, name):
    with open(work / f"{name}.jsonl", encoding="utf-8") as f:
        return [json.loads(line) for line in f]


# ---------------------------------------------------------------- translation clean-up

DE_ARTICLE = re.compile(r"^(der|die|das|ein|eine)\s+(?=[A-ZÄÖÜ])")
ES_ARTICLE = re.compile(r"^(el|la|los|las|un|una)\s+(?=\w)")
JUNK = re.compile(r"\b(etw|jdn|jdm|jmd|jmdn|jmdm|Konjunktiv|Konkinktiv)\b")
FILLER = re.compile(r"\b(algo|alguien|a alguien|jdn\.?|jdm\.?|etw\.?|jemanden|jemandem|etwas)$", re.I)


def split_translation(text, lang, pos=""):
    """'contornear algo, sortear algo' -> ['contornear', 'sortear']"""
    text = re.sub(r"\([^)]*\)|\[[^\]]*\]|\{[^}]*\}|[<>{}\[\]()]|„|“|”|\"|«|»", " ", text)
    out = []
    if pos == "phrase":  # "Ein Mann, ein Wort" is one proverb, not two words
        text = clean(text).strip(" .")
        return [text] if text and len(text) <= 70 else []
    for part in re.split(r"[,;/|]", text):
        if len(part.split()) > 2 and lang == "de" and all(w[0].isupper() for w in part.split()):
            continue  # "Kartoffel Erdapfel Ääpel": a list without separators
        part = clean(part).strip(" .:!¡¿?…-–" if len(part.split()) < 3 else " .:…-–")
        if " " in part:
            part = (DE_ARTICLE if lang == "de" else ES_ARTICLE).sub("", part)
            shorter = clean(FILLER.sub("", part))
            if shorter and lang == "es":
                part = shorter
        if JUNK.search(part):
            continue
        if part and len(part) <= 48 and len(part.split()) <= 6 and re.search(r"[^\W\d_]", part) \
                and part not in out:
            out.append(part)
    return out


# ---------------------------------------------------------------- entries

class Entry:
    __slots__ = ("lang", "w", "p", "g", "ipa", "senses", "syn", "ant", "ph", "verb", "aux", "sub", "decl", "adj", "f",
                 "tr", "own", "cooc", "general", "freq", "id", "region", "examples", "plain", "score", "native", "american")

    def __init__(self, lang, w, p, g=""):
        self.lang, self.w, self.p, self.g = lang, w, p, g
        self.ipa, self.senses, self.syn, self.ant, self.ph = "", [], [], [], []
        self.verb = self.decl = self.adj = None
        self.aux, self.sub, self.f = [], [], {}
        self.tr = collections.OrderedDict()  # general translations -> score
        self.own, self.cooc = set(), collections.Counter()
        self.general, self.freq, self.id, self.region, self.examples = [], 0.0, 0, "", []
        self.plain, self.score, self.native = [], 0.0, False
        self.american = set()


def merge_key(lang, e):
    p, g = e["p"], e.get("g", "")
    if p in ("noun", "name"):
        if lang == "de":  # die Bank (Bänke) vs. die Bank (Banken)
            return e["w"], p, g, (e.get("decl") or [""] * 8)[4]
        return e["w"], p, g
    if p == "verb" and lang == "de":  # umfahren: umgefahren / umfahren
        return e["w"], p, ((e.get("v") or {}).get("nf") or [""] * 4)[3]
    return e["w"], p


def build_entries(lang, mono, english):
    by_key = collections.OrderedDict()
    for e in mono:
        x = by_key.get(merge_key(lang, e))
        if x is None:
            x = by_key[merge_key(lang, e)] = Entry(lang, e["w"], e["p"], e.get("g", ""))
            x.native = True
        offset = f"{len(x.plain)}:"  # sense numbers restart in every merged source entry
        x.plain.append(e)
        x.ipa = x.ipa or e.get("ipa", "")
        for s in e.get("s", []):
            tags = s["t"] + ([t for t in e.get("tags", []) if t in ("transitive", "intransitive", "reflexive",
                             "pronominal", "impersonal", "separable", "inseparable")] if x.p == "verb" else [])
            x.senses.append({"i": offset + s["i"], "d": s["d"], "l": labels(tags), "raw": s["t"], "x": s["x"],
                             "t": [], "y": [], "a": []})
        for w, i in e.get("syn", []):
            x.syn.append((w, offset + i if i else ""))
        for w, i in e.get("ant", []):
            x.ant.append((w, offset + i if i else ""))
        x.ph += e.get("ph", [])
        x.verb = x.verb or e.get("v")
        x.aux = x.aux or e.get("aux", [])
        x.sub = x.sub or e.get("sub", [])
        x.decl = x.decl or e.get("decl")
        x.adj = x.adj or e.get("adj")
        x.f = x.f or e.get("f", {})
        e["offset"] = offset
        for w, _, _ in e.get("tr", []):
            x.own.update(split_translation(w, "de" if lang == "es" else "es"))
    index = collections.defaultdict(list)
    for x in by_key.values():
        index[x.w].append(x)
    # Complete them with the English Wiktionary (better conjugation tables) and add what is missing.
    en_tags = collections.defaultdict(list)
    for e in english:
        same = [x for x in index.get(e["w"], []) if x.p == e["p"]]
        if e["p"] in ("noun", "name"):
            exact = [x for x in same if x.g == e.get("g", "") or not x.g or not e.get("g")]
            same = exact or same
        en_tags[(e["w"], e["p"])] += e.get("st", [])
        if not same:
            if e.get("nf"):
                continue  # only "alternative form of ..."
            x = Entry(lang, e["w"], e["p"], e.get("g", ""))
            index[e["w"]].append(x)
            same = [x]
        for x in same:
            x.ipa = x.ipa or e.get("ipa", "")
            x.g = x.g or e.get("g", "")
            v = e.get("v")
            if v:
                mine = (x.verb or {}).get("nf")
                if lang == "es" or not mine or len(mine) < 4 or not mine[3] or \
                        set(mine[3].split("/")) & set(v["nf"][3].split("/")):
                    x.verb, x.sub = v, e.get("sub", [])
                    x.aux = x.aux or e.get("aux", [])
            x.decl = x.decl or e.get("decl")
            if e.get("adj") and (not x.adj or not x.adj[2]):
                mine = x.adj or ["", "", "", []]
                x.adj = [mine[0] or e["adj"][0], mine[1] or e["adj"][1], e["adj"][2], e["adj"][3]]
            x.f = x.f or e.get("f", {})
    for w, xs in index.items():
        for x in xs:
            if x.p not in ("noun", "name"):
                x.g = ""
            if lang == "es":
                x.region = region([s["raw"] for s in x.senses]) or region(en_tags.get((w, x.p), []))
    return index


def plausible(de, pos):
    """German nouns are capitalised and nothing else is; mismatches are extraction noise."""
    if " " in de or not de[0].isalpha():
        return True
    if pos == "noun":
        return de[0].isupper()
    return pos not in ("verb", "adj", "adv", "prep", "conj", "pron", "particle") or de[0].islower()


def compatible(a, b):
    group = {"name": "noun", "abbrev": "noun", "det": "pron", "num": "adj", "contraction": "prep", "particle": "adv"}
    return a == b or group.get(a, a) == group.get(b, b)


# ---------------------------------------------------------------- translation pairs

class Pairs:
    """Scores (spanish, german, pos) candidates. Independent confirmations add up."""

    def __init__(self):
        self.d = collections.defaultdict(float)

    def add(self, es, de, pos, points, cap=99.0):
        k = (es, de, pos)
        self.d[k] = min(max(self.d[k], cap), self.d[k] + points)


def collect_pairs(raw, es_mono, de_mono, pivot):
    direct, piv, wik = Pairs(), Pairs(), Pairs()
    genders = {"es": {}, "de": {}}
    hints = collections.defaultdict(set)  # (lang, word, translation) -> genders of word in that meaning
    for src, lang, other in ((es_mono, "es", "de"), (de_mono, "de", "es")):
        for e in src:
            sense_tags = {s["i"]: set(s["t"]) for s in e.get("s", [])}
            for w, g, i in e.get("tr", []):
                parts = split_translation(w, other, e["p"])
                tags = sense_tags.get(i, set())
                weight = 0.3 if tags & LATAM and "Spain" not in tags else 1
                for n, t in enumerate(parts):
                    if g and len(parts) == 1:
                        genders[other].setdefault(t, g)
                        hints[(other, t, e["w"])].update(g)
                    es, de = (e["w"], t) if lang == "es" else (t, e["w"])
                    first = direct.d.get((es, de, e["p"]), 0) == 0
                    direct.add(es, de, e["p"], weight * (4 if first else 0.7) / (1 + 0.15 * n), 7)
    for g in pivot:
        ess = [(t, w[1], w[2]) for w in g["es"] for t in split_translation(w[0], "es", g["p"])]
        des = [(t, w[1], w[2]) for w in g["de"] for t in split_translation(w[0], "de", g["p"])]
        for i, (es, eg, _) in enumerate(ess):
            if eg:
                genders["es"].setdefault(es, eg)
            for j, (de, dg, _) in enumerate(des):
                if dg:
                    genders["de"].setdefault(de, dg)
                    hints[("de", de, es)].update(dg)
                if eg:
                    hints[("es", es, de)].update(eg)
                piv.add(es, de, g["p"], 1.8 / math.sqrt((1 + 0.6 * i) * (1 + 0.6 * j)), 4)
    pos_name = {"substantiv": "noun", "sustantivo": "noun", "verb": "verb", "verbo": "verb", "adjektiv": "adj",
                "adjetivo": "adj", "adverb": "adv", "adverbio": "adv", "toponym": "name"}
    for file, lang in (("wikdict-es-de.sqlite3", "es"), ("wikdict-de-es.sqlite3", "de")):
        con = sqlite3.connect(f"file:{raw / file}?mode=ro", uri=True)
        for lex, w, tl, score, good in con.execute(
                "select lexentry, written_rep, trans_list, max(score), max(is_good) from translation "
                "group by lexentry, written_rep, trans_list"):
            m = re.search(r"__([^_]+)", lex or "")
            pos = pos_name.get(re.split(r"[_ ]", m.group(1).lower())[0]) if m else None
            for t in tl.split(" | "):
                for t in split_translation(t, "de" if lang == "es" else "es"):
                    es, de = (w, t) if lang == "es" else (t, w)
                    wik.add(clean(es), clean(de), pos, 1.5 if good else 0.6 if score >= 12 else 0.2, 2.5)
        con.close()
    return direct, piv, wik, genders, hints


def translated_genders(de_mono, pivot):
    """How often each gender of a Spanish word is noted where it is given as a translation."""
    votes = collections.defaultdict(collections.Counter)
    for w, g in [t[:2] for e in de_mono for t in e.get("tr", [])] + [t[:2] for e in pivot for t in e["es"]]:
        votes[w].update(g)
    return votes


def attach(index, direct, piv, wik, hints):
    """Put every scored pair on the entries of both languages."""
    total = collections.defaultdict(float)
    unknown = collections.defaultdict(float)
    for p in (direct, piv, wik):
        for (es, de, pos), s in p.d.items():
            if pos:
                total[(es, de, pos)] += s
            else:
                unknown[(es, de)] += s
    total = collections.defaultdict(float, {k: s for k, s in total.items() if plausible(k[1], k[2])})
    known = collections.defaultdict(list)
    for es, de, pos in total:
        known[(es, de)].append(pos)
    for (es, de), s in unknown.items():
        if known.get((es, de)):
            for pos in known[(es, de)]:
                total[(es, de, pos)] += s
            continue
        a = [x.p for x in index["es"].get(es, [])]
        b = [x.p for x in index["de"].get(de, [])]
        both = [p for p in a if p in b]
        guess = both or a[:1] or b[:1] or ["phrase" if " " in es or " " in de else "other"]
        for pos in dict.fromkeys(guess):
            total[(es, de, pos)] += s if both or not (a and b) else s * 0.5
    for (es, de, pos), s in total.items():
        for lang, w, t in (("es", es, de), ("de", de, es)):
            xs = index[lang].get(w, [])
            match = [x for x in xs if x.p == pos] or [x for x in xs if compatible(x.p, pos)]
            if not match:
                if s < 1.4 or (lang == "de" and w.startswith("sich ")):
                    continue
                if pos == "verb" and " " not in w and not re.search(r"[aeií]r(se)?$" if lang == "es" else r"n$", w):
                    continue
                if xs and pos in ("phrase", "other"):
                    match = xs[:1]
                elif xs and (es, de, pos) not in direct.d:
                    continue  # do not invent a new part of speech from pivot data only
                else:
                    x = Entry(lang, w, pos)
                    index[lang][w].append(x)
                    match = [x]
            own = [x for x in match if t in x.own]
            hint = hints.get((lang, w, t), set())
            fits = [x for x in match if set(x.g) & hint]
            for x in match:  # homographs: keep "Bank -> escaño" on the bench and "la cometa -> Drachen" on the kite
                factor = (0.45 if own and x not in own else 1) * (0.2 if fits and x not in fits else 1)
                x.tr[t] = max(x.tr.get(t, 0), s * factor)
    # alegrarse <-> sich freuen: show the pair under "freuen" too.
    for (es, de, pos), s in total.items():
        if de.startswith("sich ") and pos == "verb":
            for x in index["de"].get(de[5:], []):
                if x.p == "verb":
                    x.tr[es] = max(x.tr.get(es, 0), s * 0.8)


# ---------------------------------------------------------------- inflected forms

def verb_forms(x):
    if x.verb:
        for cells in x.verb.values():
            for c in cells:
                for f in c.split("/"):
                    if f:
                        yield f
    yield from x.sub


def forms_of(x):
    """Every written form that should lead to the entry."""
    out = set()
    if x.p == "verb":
        out.update(verb_forms(x))
        if x.lang == "es" and x.verb:
            part = x.verb["nf"][2].split("/")[0]
            if part.endswith("o"):
                out.update((part[:-1] + "a", part + "s", part[:-1] + "as"))
    if x.decl:
        for c in x.decl:
            out.update(c.split("/"))
    if x.adj:
        out.update(x.adj[3])
        out.update(w for w in (x.adj[0], x.adj[1].replace("am ", "")) if w)
        if x.adj[2]:
            out.update(x.adj[2] + end for end in ("e", "en", "er", "es", "em"))
    out.update(x.f.values())
    out.discard("")
    out.discard("-")
    out.discard("—")
    return out


# ---------------------------------------------------------------- example sentences

TOKEN = re.compile(r"[^\W\d_]+(?:['’-][^\W\d_]+)*")


def read_tatoeba(raw):
    sent = {"es": {}, "de": {}}
    counts = {"es": collections.Counter(), "de": collections.Counter()}
    for file, lang in (("spa.tsv.bz2", "es"), ("deu.tsv.bz2", "de")):
        with bz2.open(raw / file, "rt", encoding="utf-8") as f:
            for line in f:
                c = line.rstrip("\n").split("\t")
                text = clean(c[2])
                sent[lang][int(c[0])] = (text, "" if c[3] == "\\N" else c[3])
                counts[lang].update(TOKEN.findall(text))
    pairs = []
    with bz2.open(raw / "links.tsv.bz2", "rt") as f:
        for line in f:
            a, b = map(int, line.split("\t")[:2])
            if a in sent["es"] and b in sent["de"]:
                pairs.append((a, b))
    return sent, counts, pairs


def occurrences(counter, form, lang, pos):
    """Corpus frequency of a form; in German the capital letter tells nouns from everything else."""
    low, cap = counter[form.lower()], counter[form[:1].upper() + form[1:].lower()]
    if lang == "es":
        return low + cap
    if pos in ("noun", "name"):
        return cap * (0.05 if low > 0.25 * cap else 1)
    if pos == "abbrev" or not form.islower():
        return counter[form] * (0.05 if low > counter[form] else 1)
    return low + (cap if low > cap else 0)


def sentence_lemmas(entries, form_map, sent, pairs):
    """For every usable sentence pair: the entries that occur in each half and the words of each half."""
    phrases = collections.defaultdict(list)
    for x in entries:
        if " " in x.w:
            toks = TOKEN.findall(x.w.lower())
            if toks:
                phrases[(x.lang, max(toks, key=len))].append((x, " " + " ".join(toks) + " "))
    seen, out = set(), []
    for n, (a, b) in enumerate(pairs):
        text = {"es": sent["es"][a][0], "de": sent["de"][b][0]}
        if not all(8 <= len(t) <= 110 for t in text.values()) or (text["es"], text["de"]) in seen:
            continue
        seen.add((text["es"], text["de"]))
        halves = {}
        for lang in ("es", "de"):
            ts = [t.lower() for t in TOKEN.findall(text[lang])]
            found = {id(x): x for t in set(ts) for x in form_map[lang].get(t, ())}
            if lang == "de":  # "Der Zug fährt um acht ab" -> abfahren
                for part in re.split(r"[,;.!?]\s*", text[lang].lower()):
                    w = TOKEN.findall(part)
                    if len(w) > 1:
                        for t in set(w[:-1]):
                            for x in form_map["de"].get(t + " " + w[-1], ()):
                                found[id(x)] = x
            joined = " " + " ".join(ts) + " "
            for t in set(ts):
                for x, needle in phrases.get((lang, t), ()):
                    if needle in joined:
                        found[id(x)] = x
            words = {x.w for x in found.values()} | set(ts)
            if lang == "de":
                words |= {"sich " + x.w for x in found.values() if x.p == "verb"}
            halves[lang] = (list(found.values()), words)
        out.append((n, len(text["es"]) + len(text["de"]), halves))
    return out


def count_cooccurrence(parsed):
    """How often a candidate translation really shows up in the translated sentence."""
    for _, _, halves in parsed:
        for lang, other in (("es", "de"), ("de", "es")):
            words = halves[other][1]
            for x in halves[lang][0]:
                for t in x.tr:
                    if t in words:
                        x.cooc[t] += 1


def pick_examples(entries, parsed, sent, pairs, limit=8):
    """Short sentences whose other half contains a translation of the entry."""
    top = {id(x): set(x.general[:10]) for x in entries}
    cand = collections.defaultdict(list)
    for n, length, halves in parsed:
        quality = -abs(length - 75) / 40
        for lang, other in (("es", "de"), ("de", "es")):
            for x in halves[lang][0]:
                if top.get(id(x), set()) & halves[other][1]:
                    cand[id(x)].append((quality + 3, n))
                elif " " in x.w:
                    cand[id(x)].append((quality + 1, n))
    used = {}
    for x in entries:
        out, texts = [], set()
        for _, n in sorted(cand.get(id(x), ()), reverse=True):
            k = key(sent[x.lang][pairs[n][0 if x.lang == "es" else 1]][0])
            if k in texts:
                continue
            texts.add(k)
            out.append(used.setdefault(n, len(used) + 1))
            if len(out) == limit:
                break
        x.examples = out
    return used


# ---------------------------------------------------------------- output

SCHEMA = """
CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT) WITHOUT ROWID;
-- Entry ids are assigned by descending usefulness: "ORDER BY id" == "most common first".
CREATE TABLE entry(id INTEGER PRIMARY KEY, lang INTEGER, pos INTEGER, gender TEXT, word TEXT, key TEXT, ipa TEXT, summary TEXT);
CREATE TABLE detail(id INTEGER PRIMARY KEY, body BLOB);
CREATE TABLE verb(id INTEGER PRIMARY KEY, forms BLOB);
CREATE TABLE example(id INTEGER PRIMARY KEY, es TEXT, de TEXT, credit TEXT);
CREATE VIRTUAL TABLE word_fts USING fts5(key, content='', columnsize=0, detail=none, prefix='1 2 3', tokenize='ascii');
CREATE VIRTUAL TABLE form_fts USING fts5(form, content='', columnsize=0, detail=none, tokenize='ascii');
"""


def verb_cells(x):
    """All cells of the simple tenses in a fixed order; alternatives joined by '/' (see VerbTable.kt)."""
    tenses, size = (ES_TENSES, 7) if x.lang == "es" else (DE_TENSES, 6)
    cells = list(x.verb["nf"])
    for t in tenses:
        cells += x.verb.get(t, [""] * size)
    if x.lang == "de":
        cells.append("/".join(x.aux) or "haben")
    return cells


def main(raw, work, out):
    log("loading")
    es_mono, de_mono = load(work, "es_mono"), load(work, "de_mono")
    es_en, pivot = load(work, "es_en"), load(work, "pivot")
    log("corrected genders", len(correct_genders(es_mono, es_en, translated_genders(de_mono, pivot))))
    index = {"es": build_entries("es", es_mono, es_en), "de": build_entries("de", de_mono, load(work, "de_en"))}
    log("entries", {k: sum(map(len, v.values())) for k, v in index.items()})
    direct, piv, wik, genders, hints = collect_pairs(raw, es_mono, de_mono, pivot)
    attach(index, direct, piv, wik, hints)
    log("pairs", len(direct.d), len(piv.d), len(wik.d))

    sent, counts, pairs = read_tatoeba(raw)
    log("tatoeba", len(sent["es"]), len(sent["de"]), len(pairs))
    regions = {w: next((x.region for x in xs if x.region), "") for w, xs in index["es"].items()}

    entries = [x for lang in ("es", "de") for xs in index[lang].values() for x in xs
               if x.tr or (x.p == "verb" and x.verb and x.senses)]
    form_map = {"es": collections.defaultdict(list), "de": collections.defaultdict(list)}
    entry_forms = {}
    for x in entries:
        fs = entry_forms[id(x)] = forms_of(x)
        for f in {f.lower() for f in fs} | {x.w.lower()}:
            form_map[x.lang][f].append(x)
    parsed = sentence_lemmas(entries, form_map, sent, pairs)
    count_cooccurrence(parsed)
    log("co-occurrence", len(parsed))

    def usage(w, lang, pos):
        return math.log10(1 + 1e6 * occurrences(counts[lang], w, lang, pos) / totals[lang]) if " " not in w else 0.5

    totals = {k: sum(c.values()) for k, c in counts.items()}
    kept = []
    for x in entries:
        other = "de" if x.lang == "es" else "es"
        ranked = []
        for t, s in x.tr.items():
            if t == x.w and s < 3 and x.p not in ("name", "abbrev"):
                s *= 0.5  # identical words are usually noise from the pivots
            if x.lang == "de":  # Spanish of Spain first
                s *= {"e": 1.35, "a": 0.6}.get(regions.get(t, ""), 1)
            s *= 0.75 + 0.15 * min(usage(t, other, x.p), 3) + 0.22 * min(math.log2(1 + x.cooc[t]), 7)
            ranked.append([s, t])
        if x.lang == "de":
            score = {t: s for s, t in ranked}
            for r in ranked:
                better = score.get(SPAIN_FIRST.get(r[1]))
                if better:
                    r[0] = min(r[0], better * 0.95)
                    x.american.add(r[1])
        ranked.sort(key=lambda r: (-r[0], len(r[1])))
        if ranked:
            limit = max(MIN_SCORE, ranked[0][0] * 0.12) if ranked[0][0] >= MIN_SCORE else 0.5
            best, seen_words = [], set()
            for s, t in ranked:  # "Dios" and "dios" are the same suggestion
                if s >= limit and t.lower() not in seen_words:
                    seen_words.add(t.lower())
                    best.append(t)
            x.general = best[:MAX_TRANSLATIONS]
            x.score = ranked[0][0]
        if x.general or (x.p == "verb" and x.verb and x.senses):
            kept.append(x)
    entries = kept
    log("kept", collections.Counter(x.lang for x in entries),
        "without translation:", sum(not x.general for x in entries))

    # sense-level translations and synonyms, using the numbering of the source page
    for x in entries:
        allowed = set(x.general)
        by_i = {s["i"]: s for s in x.senses if not s["i"].endswith(":")}
        for e in x.plain:
            for t, g, i in e.get("tr", []):
                s = by_i.get(e["offset"] + i) if i else None
                if s is None and len(e.get("s", [])) == 1:
                    s = next(z for z in x.senses if z["i"].startswith(e["offset"]))
                if s is not None:
                    for part in split_translation(t, "de" if x.lang == "es" else "es"):
                        if part not in s["t"]:
                            s["t"].append(part)
        if x.lang == "de":
            for s in x.senses:
                s["t"].sort(key=lambda t: 2 if t in x.american else {"e": 0, "a": 2}.get(regions.get(t, ""), 1))
        loose_syn, loose_ant = [], []
        for items, field, loose in ((x.syn, "y", loose_syn), (x.ant, "a", loose_ant)):
            for w, i in items:
                if len(w) > 40 or w == x.w:
                    continue
                target = by_i[i][field] if i in by_i else loose
                if w not in target:
                    target.append(w)
        x.syn, x.ant = loose_syn, loose_ant

    # frequency: count every form in ~1.2M Tatoeba sentences and share it among its lemmas
    ids = {id(x) for x in entries}
    form_map = {k: {f: [x for x in xs if id(x) in ids] for f, xs in m.items()} for k, m in form_map.items()}
    for lang in ("es", "de"):
        for f, xs in form_map[lang].items():
            seen = [occurrences(counts[lang], x.w if x.w.lower() == f else f, lang, x.p) for x in xs]
            if not any(seen):
                continue
            weights = [n * (3.0 if x.w.lower() == f else 1.0) * (1 + min(x.score, 8)) * (1 + min(len(x.senses), 5)) *
                       (0.15 if x.p in ("name", "abbrev", "prefix", "suffix") else 1) for x, n in zip(xs, seen)]
            for x, w in zip(xs, weights):
                x.freq += 1e6 * max(seen) / totals[lang] * w / sum(weights)
    entries.sort(key=lambda x: (-(math.log1p(x.freq * 20) + 0.25 * min(x.score, 8) + 0.1 * min(len(x.general), 8)
                                  + (0.3 if x.native else 0) - (0 if x.general else 3)
                                  - (1 if x.p in ("name", "abbrev", "prefix", "suffix") else 0)), x.lang, x.w))
    for i, x in enumerate(entries, 1):
        x.id = i
    log("ranked")
    used = pick_examples(entries, parsed, sent, pairs)
    log("examples", len(used), "entries with examples", sum(bool(x.examples) for x in entries))

    lookup = {"es": {}, "de": {}}
    for x in entries:
        lookup[x.lang].setdefault(x.w, []).append(x)

    def link(w, lang, pos, american=()):
        """(word, gender, target id, region)"""
        xs = lookup[lang].get(w) or []
        if not xs and lang == "de" and w.startswith("sich "):
            xs = lookup[lang].get(w[5:], [])
        x = next((x for x in xs if x.p == pos), None) or next((x for x in xs if compatible(x.p, pos)), None) or \
            (xs[0] if xs else None)
        g = ""
        if pos in ("noun", "name") or (x and x.p == "noun"):
            g = (x.g if x else "") or genders[lang].get(w, "")
        return w, g, x.id if x else 0, "a" if w in american else regions.get(w, "") if lang == "es" else ""

    out.unlink(missing_ok=True)
    con = sqlite3.connect(out)
    con.executescript("PRAGMA page_size=4096; PRAGMA journal_mode=OFF; PRAGMA synchronous=OFF;" + SCHEMA)
    con.execute("BEGIN")
    names = sorted(set(LABELS.values()))
    label_ids = {n: i for i, n in enumerate(names)}
    for x in entries:
        other = "de" if x.lang == "es" else "es"
        senses = []
        # Senses with a translation first; the source order is otherwise kept.
        for s in sorted(x.senses, key=lambda s: not s["t"])[:14]:
            senses.append({
                "d": s["d"] if len(s["d"]) <= 280 else s["d"][:277].rsplit(" ", 1)[0] + "…",
                "l": s["l"], "x": s["x"][0] if s["x"] else "",
                "t": [link(t, other, x.p, x.american) for t in s["t"][:8]],
                "y": [link(w, x.lang, x.p) for w in s["y"][:10]], "a": [link(w, x.lang, x.p) for w in s["a"][:6]]})
        phrases = {}
        for w, sense in x.ph:
            if len(w) <= 70 and w not in phrases and w != x.w:
                phrases[w] = sense[:160]
        body = {
            "word": x.w, "senses": senses, "translations": [link(t, other, x.p, x.american) for t in x.general],
            "synonyms": [link(w, x.lang, x.p) for w in x.syn[:16]],
            "antonyms": [link(w, x.lang, x.p) for w in x.ant[:10]],
            "phrases": [(w, d, next((z.id for z in lookup[x.lang].get(w, [])), 0))
                        for w, d in sorted(phrases.items(), key=lambda p: not p[1])[:20]],
            "declension": x.decl or [], "adjective": x.adj[:3] if x.adj and (x.adj[0] or x.adj[2]) else [],
            "forms": [x.f.get("pl", ""), x.f.get("f", ""), x.f.get("fpl", "")] if x.f and x.p != "verb" else [],
            "examples": x.examples}
        summary = ", ".join(x.general[:4]) or (x.senses[0]["d"][:80] if x.senses else "")
        k = key(x.w)
        if not k:
            continue
        con.execute("INSERT INTO entry VALUES(?,?,?,?,?,?,?,?)",
                    (x.id, LANG[x.lang], POS_IDS[x.p], x.g, x.w, k, x.ipa, summary))
        con.execute("INSERT INTO detail VALUES(?,?)", (x.id, encode_detail(body, label_ids)))
        if x.verb:
            con.execute("INSERT INTO verb VALUES(?,?)", (x.id, encode_verb(x.w, verb_cells(x))))
        words = [k]
        alt = umlaut_key(x.w) if x.lang == "de" else None
        if alt:
            words.append(alt)
        con.execute("INSERT INTO word_fts(rowid,key) VALUES(?,?)", (x.id, " ".join(words)))
        fs = set()
        for f in entry_forms[id(x)]:
            # "fährt ab" is indexed as the single term "fahrtab"
            fs.add(key(f).replace(" ", ""))
            if x.lang == "de" and umlaut_key(f):
                fs.add(umlaut_key(f).replace(" ", ""))
        fs -= {"", k}
        if fs:
            con.execute("INSERT INTO form_fts(rowid,form) VALUES(?,?)", (x.id, " ".join(sorted(fs))))
    for n, i in sorted(used.items(), key=lambda p: p[1]):
        (es, eu), (de, du) = sent["es"][pairs[n][0]], sent["de"][pairs[n][1]]
        con.execute("INSERT INTO example VALUES(?,?,?,?)", (i, es, de, f"{pairs[n][0]}:{eu} {pairs[n][1]}:{du}"))
    con.execute("CREATE INDEX entry_key ON entry(key)")
    digest = hashlib.sha256()
    for name in ("es_mono", "de_mono", "es_en", "de_en", "pivot"):
        digest.update((work / f"{name}.jsonl").read_bytes())
    con.executemany("INSERT INTO meta VALUES(?,?)", [
        ("schema", str(SCHEMA_VERSION)), ("built", time.strftime("%Y-%m-%d", time.gmtime())),
        ("sources", digest.hexdigest()[:16]), ("entries", str(len(entries))), ("labels", "\n".join(names))])
    con.execute("COMMIT")
    con.executescript("INSERT INTO word_fts(word_fts) VALUES('optimize'); INSERT INTO form_fts(form_fts) VALUES('optimize');"
                      "ANALYZE; VACUUM;")
    try:
        for name, size in con.execute("select name, sum(pgsize)/1048576.0 s from dbstat group by 1 order by 2 desc limit 12"):
            log(f"  {name:24} {size:6.1f} MB")
    except sqlite3.OperationalError:
        pass
    con.close()
    log("done", f"{out.stat().st_size / 1048576:.1f} MB")


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3]))

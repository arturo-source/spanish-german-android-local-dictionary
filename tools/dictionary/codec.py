"""Compact binary encoding of an entry's details. Mirrors `EntryCodec.kt`.

Positional, no field names: varints, length-prefixed UTF-8 and front-coded inflection tables
("gehst" after "gehe" is stored as <3 shared chars>"st"). Measured on 2,000 entries: 277 bytes and
1.2 us per entry, against 440 bytes / 2.2 us for JSON and 364 bytes / 1.9 us for CBOR.
"""
GENDER_BITS = {"m": 1, "f": 2, "n": 4}
REGION = {"": 0, "e": 1, "a": 2}


class Writer:
    def __init__(self):
        self.b = bytearray()

    def int(self, n):
        while n > 127:
            self.b.append(n & 127 | 128)
            n >>= 7
        self.b.append(n)

    def str(self, s):
        raw = s.encode("utf-8")
        self.int(len(raw))
        self.b += raw

    def list(self, items, write):
        self.int(len(items))
        for x in items:
            write(x)

    def link(self, x):
        """(word, gender, id, region)"""
        word, gender, target, region = x
        flags = sum(GENDER_BITS[g] for g in gender) | REGION[region] << 3 | (32 if target else 0)
        self.b.append(flags)
        self.str(word)
        if target:
            self.int(target)

    def cells(self, base, cells):
        """Front coding: every cell shares a prefix with the previous non-empty one."""
        self.int(len(cells))
        previous = base
        for c in cells:
            n = 0
            while n < len(c) and n < len(previous) and c[n] == previous[n]:
                n += 1
            self.int(n)
            self.str(c[n:])
            if c:
                previous = c


def encode_detail(d, label_ids):
    w = Writer()
    w.list(d["translations"], w.link)

    def sense(s):
        w.str(s["d"])
        w.list([label_ids[x] for x in s["l"]], w.int)
        w.list(s["t"], w.link)
        w.list(s["y"], w.link)
        w.list(s["a"], w.link)
        w.str(s["x"])

    w.list(d["senses"], sense)
    w.list(d["synonyms"], w.link)
    w.list(d["antonyms"], w.link)

    def phrase(p):
        w.str(p[0])
        w.str(p[1])
        w.int(p[2])

    w.list(d["phrases"], phrase)
    w.cells(d["word"], d["declension"])
    w.cells(d["word"], d["adjective"])
    w.cells(d["word"], d["forms"])
    w.list(d["examples"], w.int)
    return bytes(w.b)


def encode_verb(word, cells):
    w = Writer()
    w.cells(word, cells)
    return bytes(w.b)

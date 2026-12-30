"""Quality checks. The first class needs nothing; the second one checks the committed database.

python3 -m unittest discover -s tools/dictionary
"""
import gzip
import json
import re
import shutil
import sqlite3
import tempfile
import unittest
from pathlib import Path

from build import plausible, split_translation
from codec import Writer
from genders import correct_genders
from normalize import key, umlaut_key

HERE = Path(__file__).parent
DB = HERE.parent.parent / "app/src/main/assets/dictionary.bin"


class PipelineTest(unittest.TestCase):
    def test_normalisation_vectors(self):
        for text, expected in json.loads((HERE / "normalization_vectors.json").read_text("utf-8")):
            self.assertEqual(expected, key(text), text)

    def test_umlaut_key(self):
        self.assertEqual("muede", umlaut_key("müde"))
        self.assertIsNone(umlaut_key("Haus"))

    def test_split_translation(self):
        self.assertEqual(["contornear", "sortear", "atropellar"],
                         split_translation("contornear algo, sortear algo, atropellar", "es"))
        self.assertEqual(["Automobil", "Wagen"], split_translation("Automobil/Wagen", "de"))
        self.assertEqual(["Ein Mann, ein Wort"], split_translation("Ein Mann, ein Wort", "de", "phrase"))
        self.assertEqual(["Hund"], split_translation("der Hund (Tier)", "de"))

    def test_german_capitalisation(self):
        self.assertFalse(plausible("Booten", "verb"))
        self.assertFalse(plausible("haus", "noun"))
        self.assertTrue(plausible("sich freuen", "verb"))

    def test_spanish_genders_are_corrected(self):
        def noun(w, g, **forms):
            return {"w": w, "p": "noun", "g": g, "f": forms}

        mono = [noun("valentía", "m"), noun("budismo", "f"), noun("día", "m"), noun("niño", "mf", f="niña"),
                noun("cliente", "mf", f="clienta"), noun("cura", "m"), noun("cura", "f"), noun("aracnoides", "f"),
                noun("viaje de ida", "f"), noun("boca a boca", "m")]
        english = [noun("valentía", "f"), noun("budismo", "m"), noun("día", "m"), noun("cura", "f"),
                   noun("aracnoides", "m"), noun("viaje", "m"), noun("boca", "f")]
        correct_genders(mono, english, {})
        self.assertEqual(["f", "m", "m", "m", "mf", "m", "f", "f", "m", "m"], [e["g"] for e in mono])

    def test_front_coding(self):
        w = Writer()
        w.cells("gehen", ["gehe", "", "gehst"])
        self.assertEqual(bytes([3, 4, 0, 0, 0, 3, 2]) + b"st", bytes(w.b))


@unittest.skipUnless(DB.exists(), "database not built")
class DatabaseTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.dir = tempfile.TemporaryDirectory()
        path = Path(cls.dir.name) / "d.db"
        with gzip.open(DB) as src, open(path, "wb") as dst:
            shutil.copyfileobj(src, dst)
        cls.db = sqlite3.connect(path)

    @classmethod
    def tearDownClass(cls):
        cls.db.close()
        cls.dir.cleanup()

    def summaries(self, lang, word):
        return [r[0] for r in self.db.execute(
            "select summary from entry where lang=? and word=? order by id", (lang == "de", word))]

    def first(self, lang, word):
        return self.summaries(lang, word)[0].split(", ")[0]

    def test_common_words(self):
        for es, de in (("casa", "Haus"), ("comer", "essen"), ("perro", "Hund"), ("ordenador", "Computer"),
                       ("coche", "Auto"), ("rápido", "schnell"), ("zumo", "Saft"), ("ir", "gehen"), ("agua", "Wasser")):
            self.assertEqual(de, self.first("es", es), es)

    def test_spanish_of_spain_goes_first(self):
        for de, es in (("Computer", "ordenador"), ("Kartoffel", "patata"), ("Saft", "zumo"), ("Handy", "móvil"),
                       ("Auto", "coche"), ("Brille", "gafas"), ("Erbse", "guisante"), ("Wohnung", "piso")):
            self.assertEqual(es, self.first("de", de), de)

    def test_pronunciation_of_spain(self):
        ipa = self.db.execute("select ipa from entry where word='cereza' and pos=1").fetchone()[0]
        self.assertEqual("[θeˈɾeθa]", ipa)

    def test_genders(self):
        for word, g in (("Haus", "n"), ("Mädchen", "n"), ("Tisch", "m"), ("Lampe", "f"), ("problema", "m"), ("mano", "f"),
                        ("valentía", "f"), ("cortina", "f"), ("budismo", "m"), ("niño", "m"), ("estación de metro", "f")):
            self.assertEqual(g, self.db.execute(
                "select gender from entry where word=? and pos=1 order by id", (word,)).fetchone()[0], word)

    def test_inflected_forms_lead_to_the_lemma(self):
        for form, lemma in (("fui", "ir"), ("ging", "gehen"), ("fahrtab", "abfahren"), ("hauser", "Haus"),
                            ("haeuser", "Haus"), ("comisteis", "comer"), ("schonste", "schön"), ("gegangen", "gehen")):
            words = [r[0] for r in self.db.execute(
                "select word from entry where id in (select rowid from form_fts where form_fts match ?)", (form,))]
            self.assertIn(lemma, words, form)

    def test_verbs_have_tables(self):
        total, with_table = self.db.execute(
            "select count(*), count(v.id) from (select id from entry where pos=3 order by id limit 4000) e "
            "left join verb v using(id)").fetchone()
        self.assertGreater(with_table / total, 0.97)

    def test_integrity(self):
        self.assertEqual("ok", self.db.execute("pragma integrity_check").fetchone()[0])
        self.assertGreater(self.db.execute("select count(*) from entry").fetchone()[0], 150_000)
        orphans = self.db.execute("select count(*) from entry left join detail using(id) where body is null").fetchone()[0]
        self.assertEqual(0, orphans)
        for (w,) in self.db.execute("select summary from entry where id < 20000"):
            self.assertIsNone(re.search(r"[<>{}\[\]|]", w), w)


if __name__ == "__main__":
    unittest.main()

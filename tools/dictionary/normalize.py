"""Search-key normalisation.

IMPORTANT: this must behave exactly like `Normalizer.kt` in the `:core` module, because keys
written here are compared with keys computed on the phone. Both sides are tested against the
same vectors (`normalization_vectors.json`).
"""
import re
import unicodedata

_SPECIAL = str.maketrans({"ß": "ss", "æ": "ae", "œ": "oe", "ø": "o", "ł": "l", "đ": "d"})
_UMLAUT = str.maketrans({"ä": "ae", "ö": "oe", "ü": "ue"})


def key(text: str) -> str:
    """'Straßen-Café ' -> 'strassen cafe'"""
    text = unicodedata.normalize("NFD", text.lower().translate(_SPECIAL))
    out = []
    for ch in text:
        if unicodedata.category(ch) == "Mn":
            continue
        out.append(ch if ch.isalnum() else " ")
    return " ".join("".join(out).split())


def umlaut_key(text: str):
    """'müde' -> 'muede' (how people type umlauts on a Spanish keyboard); None if no umlauts."""
    low = unicodedata.normalize("NFC", text.lower())
    alt = low.translate(_UMLAUT)
    return key(alt) if alt != low else None


_SPACES = re.compile(r"\s+")


def clean(text: str) -> str:
    return _SPACES.sub(" ", text.replace("\u00ad", "").replace("\u200e", "")).strip()

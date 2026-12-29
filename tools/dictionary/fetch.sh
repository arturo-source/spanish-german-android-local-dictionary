#!/usr/bin/env bash
# Downloads the raw sources (~3.5 GB on disk) into $1. Existing files are kept.
set -euo pipefail
out="${1:?usage: fetch.sh <dir>}"; mkdir -p "$out"; cd "$out"
K=https://kaikki.org
T=https://downloads.tatoeba.org/exports/per_language
W=https://download.wikdict.com/dictionaries/sqlite/2
get() { [ -s "$1" ] || { curl -sfL --retry 3 -o "$1.part" "$2" && mv "$1.part" "$1"; }; }
get es-extract.jsonl.gz   $K/eswiktionary/raw-wiktextract-data.jsonl.gz &
get de-extract.jsonl.gz   $K/dewiktionary/raw-wiktextract-data.jsonl.gz &
get en-es.jsonl           $K/dictionary/Spanish/kaikki.org-dictionary-Spanish.jsonl &
get en-de.jsonl           $K/dictionary/German/kaikki.org-dictionary-German.jsonl &
get wikdict-de-es.sqlite3 $W/de-es.sqlite3 &
get wikdict-es-de.sqlite3 $W/es-de.sqlite3 &
get links.tsv.bz2         $T/spa/spa-deu_links.tsv.bz2 &
get spa.tsv.bz2           $T/spa/spa_sentences_detailed.tsv.bz2 &
get deu.tsv.bz2           $T/deu/deu_sentences_detailed.tsv.bz2 &
# English Wiktionary is only a pivot: keep just the entries translated into both languages.
[ -s en-en.jsonl ] || { curl -sfL --retry 3 $K/dictionary/English/kaikki.org-dictionary-English.jsonl \
  | grep -F '"lang_code": "es"' | grep -F '"lang_code": "de"' > en-en.jsonl.part && mv en-en.jsonl.part en-en.jsonl; } &
fail=0; for job in $(jobs -p); do wait "$job" || fail=1; done; exit $fail

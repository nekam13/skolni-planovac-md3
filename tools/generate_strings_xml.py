#!/usr/bin/env python3
"""Vygeneruje res/values/strings.xml a res/values-en/strings.xml z reportu extrakce.

České texty jsou zdrojem pravdy, anglické překlady jsou v tools/translations_en.json.
Chybějící překlad se do values-en nezapíše, takže se automaticky použije čeština.
"""
import json
import os
import re
import xml.sax.saxutils

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPORT = os.path.join(ROOT, "build/extraction-report.json")
TRANSLATIONS = os.path.join(ROOT, "tools/translations_en.json")
VALUES = os.path.join(ROOT, "app/src/main/res/values/strings_ui.xml")
VALUES_EN = os.path.join(ROOT, "app/src/main/res/values-en/strings_ui.xml")
EXTRA_CS = os.path.join(ROOT, "tools/strings_cs.json")


PLACEHOLDER = re.compile(r"%(?!\d+\$[sd])")


def escape(value):
    # Literální procenta musí být zdvojená, jinak String.format selže.
    value = PLACEHOLDER.sub("%%", value)
    return xml.sax.saxutils.escape(value).replace("'", "\\'").replace('"', '\\"')


def load_extra():
    if not os.path.exists(EXTRA_CS):
        return {}
    with open(EXTRA_CS, encoding="utf-8") as handle:
        return json.load(handle)


def main():
    with open(REPORT, encoding="utf-8") as handle:
        report = json.load(handle)
    entries = dict(report["entries"])
    entries.update(load_extra())
    entries = dict(sorted(entries.items()))
    translations = {}
    if os.path.exists(TRANSLATIONS):
        with open(TRANSLATIONS, encoding="utf-8") as handle:
            translations = json.load(handle)

    header = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- Generováno nástrojem tools/generate_strings_xml.py, neupravuj ručně. -->\n"
        '<resources>\n'
    )
    cs_lines = []
    en_lines = []
    missing = []
    for key, value in entries.items():
        cs_lines.append(f'    <string name="{key}">{escape(value)}</string>')
        translated = translations.get(key)
        if translated:
            en_lines.append(f'    <string name="{key}">{escape(translated)}</string>')
        else:
            missing.append(key)
    with open(VALUES, "w", encoding="utf-8") as handle:
        handle.write(header + "\n".join(cs_lines) + "\n</resources>\n")
    os.makedirs(os.path.dirname(VALUES_EN), exist_ok=True)
    with open(VALUES_EN, "w", encoding="utf-8") as handle:
        handle.write(header + "\n".join(en_lines) + "\n</resources>\n")
    print(f"cs: {len(cs_lines)}, en: {len(en_lines)}, chybí překlad: {len(missing)}")
    if missing:
        print("chybí:", ", ".join(missing[:20]))


if __name__ == "__main__":
    main()

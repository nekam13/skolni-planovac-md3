#!/usr/bin/env python3
"""Extrahuje české texty z Compose UI do resources.

Použití:
    python3 tools/extract_strings.py            # jen report do build/extraction-report.json
    python3 tools/extract_strings.py --write    # přepíše zdroje na stringResource(R.string.…)
"""
import json
import os
import re
import sys
import unicodedata

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
UI_ROOT = os.path.join(ROOT, "app/src/main/java/cz/skolnicek/app/ui")
STRING_RE = re.compile(r'"(?:[^"\\]|\\.)*"')
CZECH_RE = re.compile(r"[ěščřžýáíéúůťďňóĚŠČŘŽÝÁÍÉÚŮŤĎŇÓ]")
FUN_RE = re.compile(r"^\s*(private |internal |public )?(suspend )?fun\b")


def slug(text):
    decomposed = unicodedata.normalize("NFKD", text)
    ascii_text = "".join(c for c in decomposed if not unicodedata.combining(c)).lower()
    ascii_text = re.sub(r"[^a-z0-9]+", "_", ascii_text).strip("_")
    ascii_text = ascii_text[:48].rstrip("_") or "text"
    return "t_" + ascii_text if ascii_text[0].isdigit() else ascii_text


def iter_files():
    for dirpath, _dirnames, filenames in os.walk(UI_ROOT):
        for name in sorted(filenames):
            if name.endswith(".kt"):
                yield os.path.join(dirpath, name)


def composable_lines(lines):
    """Indexy řádků, které leží v těle @Composable funkce (podle párování závorek)."""
    inside = set()
    index = 0
    while index < len(lines):
        if not lines[index].strip().startswith("@Composable"):
            index += 1
            continue
        # najdi deklaraci funkce do tří řádků
        fun_index = None
        for probe in range(index + 1, min(index + 4, len(lines))):
            if FUN_RE.match(lines[probe]):
                fun_index = probe
                break
            if lines[probe].strip().startswith("@") or not lines[probe].strip():
                continue
            break
        if fun_index is None:
            index += 1
            continue
        depth = 0
        started = False
        cursor = fun_index
        while cursor < len(lines):
            for char in lines[cursor]:
                if char == "{":
                    depth += 1
                    started = True
                elif char == "}":
                    depth -= 1
            inside.add(cursor)
            if started and depth <= 0:
                break
            cursor += 1
        index = cursor + 1
    return inside


def find_literals(line):
    """Vrátí (start, end) českých literálů; ignoruje vnořené řetězce v ${...}."""
    spans = []
    index = 0
    in_string = False
    template_depth = 0
    start = 0
    while index < len(line):
        char = line[index]
        if not in_string:
            if char == '"':
                in_string = True
                start = index
            index += 1
            continue
        if char == "\\":
            index += 2
            continue
        if template_depth == 0 and char == "$" and index + 1 < len(line) and line[index + 1] == "{":
            template_depth = 1
            index += 2
            continue
        if template_depth > 0:
            if char == "{":
                template_depth += 1
            elif char == "}":
                template_depth -= 1
            elif char == '"':
                probe = index + 1
                while probe < len(line):
                    if line[probe] == "\\":
                        probe += 2
                        continue
                    if line[probe] == '"':
                        break
                    probe += 1
                index = probe + 1
                continue
            index += 1
            continue
        if char == '"':
            spans.append((start, index))
            in_string = False
        index += 1
    return spans


def scan(path):
    with open(path, encoding="utf-8") as handle:
        lines = handle.read().split("\n")
    inside = composable_lines(lines)
    hits = []
    for index, line in enumerate(lines):
        for start, end in find_literals(line):
            inner = line[start + 1:end]
            if CZECH_RE.search(inner):
                hits.append((index, inner, index in inside))
    return lines, hits


def main():
    write = "--write" in sys.argv
    entries = {}
    keys = {}
    manual = []
    replaced = 0
    for path in iter_files():
        lines, hits = scan(path)
        if not hits:
            continue
        changed = False
        for index, inner, in_composable in hits:
            if "$" in inner:
                manual.append([os.path.relpath(path, ROOT), index + 1, inner, "interpolace"])
                continue
            if not in_composable:
                manual.append([os.path.relpath(path, ROOT), index + 1, inner, "mimo composable"])
                continue
            key = keys.get(inner)
            if key is None:
                base = slug(inner)
                key = base
                counter = 2
                while key in entries and entries[key] != inner:
                    key = f"{base}_{counter}"
                    counter += 1
                keys[inner] = key
                entries[key] = inner
            lines[index] = lines[index].replace(f'"{inner}"', f"stringResource(R.string.{key})", 1)
            changed = True
            replaced += 1
        if changed and write:
            text = "\n".join(lines)
            if "import androidx.compose.ui.res.stringResource" not in text and "stringResource(" in text:
                text = text.replace(
                    "\nimport androidx.compose",
                    "\nimport androidx.compose.ui.res.stringResource\nimport androidx.compose",
                    1,
                )
            with open(path, "w", encoding="utf-8") as handle:
                handle.write(text)
    os.makedirs(os.path.join(ROOT, "build"), exist_ok=True)
    with open(os.path.join(ROOT, "build/extraction-report.json"), "w", encoding="utf-8") as handle:
        json.dump({"entries": entries, "manual": manual}, handle, ensure_ascii=False, indent=1)
    print(f"k překladu: {len(entries)}, ručně: {len(manual)}, nahrazeno: {replaced}, zapsáno: {write}")


if __name__ == "__main__":
    main()

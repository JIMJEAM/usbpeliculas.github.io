#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Añade canales nuevos del M3U origen después de las primeras 575 líneas.

Ejecutar con: python update_canales_autorizados.py
"""

import os
import re
import tempfile
from pathlib import Path
from urllib.parse import urlsplit
from urllib.request import Request, urlopen


SOURCE_URL = "https://raw.githubusercontent.com/TVPRO20/Megatv23/master/tv23.m3u"
PREFIX_LINE_COUNT = 575
TARGET_PATH = Path(__file__).resolve().with_name("canales-autorizados.m3u")


def fetch_source():
    request = Request(SOURCE_URL, headers={"User-Agent": "CanalesAutorizadosUpdater/1.0"})
    with urlopen(request, timeout=30) as response:
        encoding = response.headers.get_content_charset() or "utf-8"
        return response.read().decode(encoding, errors="strict")


def parse_m3u_entries(text):
    text = text.lstrip("\ufeff")
    if not text.lstrip().startswith("#EXTM3U"):
        raise ValueError("La respuesta de origen no es una lista M3U válida.")

    entries = []
    incomplete = 0
    pending = []

    for raw_line in text.splitlines():
        line = raw_line.strip()
        if not line or line == "#EXTM3U":
            continue
        if line.startswith("#EXTINF:"):
            if pending:
                incomplete += 1
            pending = [line]
        elif pending and line.startswith("#"):
            pending.append(line)
        elif pending:
            parsed_url = urlsplit(line)
            if parsed_url.scheme and parsed_url.netloc:
                entries.append((pending + [line], line))
            else:
                incomplete += 1
            pending = []

    if pending:
        incomplete += 1

    if not entries:
        raise ValueError("La lista origen no contiene entradas M3U completas.")
    return entries, incomplete


def write_atomically(path, content):
    with tempfile.NamedTemporaryFile(
        mode="w",
        encoding="utf-8",
        newline="",
        dir=str(path.parent),
        prefix=path.name + ".",
        suffix=".tmp",
        delete=False,
    ) as temporary:
        temporary.write(content)
        temporary_path = temporary.name

    try:
        os.replace(temporary_path, path)
    except OSError:
        if os.path.exists(temporary_path):
            os.unlink(temporary_path)
        raise


def update_playlist(source_text):
    with TARGET_PATH.open("r", encoding="utf-8", newline="") as playlist_file:
        current_text = playlist_file.read()

    lines = current_text.splitlines(keepends=True)
    if not lines or lines[0].strip() != "#EXTM3U":
        raise ValueError(f"{TARGET_PATH.name} no comienza con #EXTM3U.")
    if len(lines) < PREFIX_LINE_COUNT:
        raise ValueError(
            f"{TARGET_PATH.name} tiene {len(lines)} líneas; "
            f"se requieren al menos {PREFIX_LINE_COUNT}."
        )

    source_entries, incomplete = parse_m3u_entries(source_text)
    existing_urls = {
        line.strip()
        for line in current_text.splitlines()
        if line.strip() and not line.lstrip().startswith("#")
    }

    seen_source_urls = set()
    additions = []
    skipped_existing = 0
    skipped_source_duplicates = 0

    for entry_lines, url in source_entries:
        if url in seen_source_urls:
            skipped_source_duplicates += 1
            continue
        seen_source_urls.add(url)
        if url in existing_urls:
            skipped_existing += 1
            continue
        additions.append(entry_lines)
        existing_urls.add(url)

    if not additions:
        return len(source_entries), 0, skipped_existing, skipped_source_duplicates, incomplete

    newline_match = re.search(r"\r\n|\n|\r", current_text)
    newline = newline_match.group(0) if newline_match else "\n"
    prefix = lines[:PREFIX_LINE_COUNT]
    remainder = lines[PREFIX_LINE_COUNT:]

    separator_lines = []
    while remainder and not remainder[0].strip():
        separator_lines.append(remainder.pop(0))

    insertion_point = "".join(prefix + separator_lines)
    if insertion_point and not insertion_point.endswith(("\n", "\r")):
        insertion_point += newline
    new_entries = newline.join(
        line for entry_lines in additions for line in entry_lines
    ) + newline
    updated_text = insertion_point + new_entries + "".join(remainder)
    write_atomically(TARGET_PATH, updated_text)

    return len(source_entries), len(additions), skipped_existing, skipped_source_duplicates, incomplete


def main():
    source_text = fetch_source()
    total, added, existing, source_duplicates, incomplete = update_playlist(source_text)
    print(f"Entradas completas en el origen: {total}")
    print(f"Canales nuevos agregados después de la línea {PREFIX_LINE_COUNT}: {added}")
    print(f"URLs ya presentes en la lista: {existing}")
    print(f"URLs duplicadas en el origen: {source_duplicates}")
    print(f"Entradas incompletas omitidas: {incomplete}")


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""Covers get renamed in the libretro collection, but the game database keeps the old names.

Writes old name -> current name for every cover that is missing, so those games get their art back.
usage: moved-covers.py <folder with the libretro-thumbnails clones (no checkout needed)>
"""
import re, sqlite3, subprocess, sys, unicodedata
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATABASE = ROOT / "lemuroid-metadata-libretro-db/src/main/assets/libretro-db.sqlite"
OUTPUT = ROOT / "lemuroid-app/src/main/assets/moved-covers.tsv"
SYSTEMS = {
    "gb": "Nintendo - Game Boy",
    "gbc": "Nintendo - Game Boy Color",
    "gba": "Nintendo - Game Boy Advance",
    "nds": "Nintendo - Nintendo DS",
    "3ds": "Nintendo - Nintendo 3DS",
}
REGIONS = {"USA", "Europe", "World", "Japan", "Australia", "Germany", "France", "Spain", "Italy", "Korea", "China", "Netherlands", "Brazil", "Asia", "Taiwan", "UK", "Sweden", "Denmark", "Norway", "Finland", "Russia", "Portugal", "Canada"}
UNUSUAL = re.compile(r"\b(Demo|Kiosk|Beta|Proto|Sample|Pirate|Unl|Hack|Aftermarket|Program)\b", re.I)


def title(name):
    name = re.sub(r"(\s*[\[(][^\[\]()]*[\])])+\s*$", "", name)
    name = unicodedata.normalize("NFKD", name.lower())
    return " ".join(re.findall(r"[^\W_]+", "".join(c for c in name if not unicodedata.combining(c))))


def tags(name):
    return {part.strip() for group in re.findall(r"\(([^()]*)\)", name) for part in group.split(",")}


def main(clones):
    database = sqlite3.connect(f"file:{DATABASE}?mode=ro", uri=True)
    lines = []
    for system, full_name in SYSTEMS.items():
        listing = subprocess.run(
            ["git", "-C", str(Path(clones) / full_name.replace(" ", "_")), "ls-tree", "-z", "HEAD:Named_Boxarts"],
            check=True, capture_output=True, text=True,
        ).stdout.split("\0")
        files = {}
        for line in filter(None, listing):
            details, name = line.split("\t", 1)
            files[name.removesuffix(".png")] = details.startswith("100")
        by_title = defaultdict(list)
        for name, regular in files.items():
            if regular:
                by_title[title(name)].append(name)
        wanted = {
            re.sub(r"[&*/:`<>?\\|]", "_", artwork or name)
            for name, artwork in database.execute(
                "select name, artwork from games where system = ? and artwork is not null", (system,))
        }
        missing = sorted(wanted - files.keys())
        found = 0
        for old in missing:
            mine = tags(old)

            def score(new):
                theirs = tags(new)
                shared = mine & theirs
                return (
                    bool(UNUSUAL.search(new)) == bool(UNUSUAL.search(old)),
                    bool(shared & REGIONS),
                    len(shared),
                    "USA" in theirs, "World" in theirs, "Europe" in theirs,
                    -len(theirs), new,
                )

            options = by_title.get(title(old))
            if options:
                lines.append(f"{full_name}\t{old}\t{max(options, key=score)}")
                found += 1
        print(f"{system}: {len(wanted)} covers, {len(missing)} missing, {found} found under another name")
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text("\n".join(lines) + "\n", encoding="utf-8")


main(sys.argv[1])

"""Builds the release date table of the library from a checkout of github.com/libretro/libretro-database.

Usage: python3 tools/release-dates.py <libretro-database folder>
One file per console, one title per line: simplified title, tab, region and yyyymm pairs (U, E or J, month 00 = unknown).
"""
import collections, pathlib, re, sys, unicodedata

source = pathlib.Path(sys.argv[1]) / "metadat"
target = pathlib.Path(__file__).parent.parent / "lemuroid-app/src/main/assets/release-dates"

CONSOLES = {
    "gb": ("Nintendo - Game Boy", ["releaseyear", "releasemonth"]),
    "gbc": ("Nintendo - Game Boy Color", ["releaseyear", "releasemonth"]),
    "gba": ("Nintendo - Game Boy Advance", ["releaseyear", "releasemonth"]),
    "nds": ("Nintendo - Nintendo DS", ["gametdb", "releaseyear"]),
    "3ds": ("Nintendo - Nintendo 3DS", ["gametdb"]),
}


def simplify(title):
    """Has to give the same result as ReleaseDates.simplify in the app."""
    title = re.sub(r"\([^()]*\)|\[[^\[\]]*\]", " ", title)
    title = unicodedata.normalize("NFD", title).lower().replace("&", " and ")
    title = re.sub(r"[\u0300-\u036f'\u2019]", "", title)
    words = re.sub(r"[^\w]|_", " ", title).split()
    return "".join(word for word in words if word not in ("the", "a", "an", "version"))


def region(title):
    tags = {tag.strip() for group in re.findall(r"\(([^()]*)\)", title) for tag in group.split(",")}
    if tags & {"USA", "World", "Canada"}:
        return "U"
    return "J" if tags & {"Japan", "Korea", "China", "Taiwan"} else "E"


# Well known games (American release) that the source dates wrongly or without the month.
CORRECTIONS = {
    "gb": {"pokemonred": 199809, "pokemonblue": 199809, "pokemonyellowspecialpikachuedition": 199910},
    "gbc": {"pokemongold": 200010, "pokemonsilver": 200010, "pokemoncrystal": 200107},
    "gba": {"pokemonemerald": 200505},
    "nds": {
        "pokemonmysterydungeonexplorersofdarkness": 200804,
        "pokemonmysterydungeonexplorersofsky": 200910,
        "mariokartds": 200511,
        "professorlaytonandcuriousvillage": 200802,
    },
    "3ds": {
        "pokemonomegaruby": 201411,
        "pokemonalphasapphire": 201411,
        "pokemonsupermysterydungeon": 201511,
        "pokemonrumbleblast": 201110,
        "supermario3dland": 201111,
        "supersmashbrosfornintendo3ds": 201410,
    },
}

target.mkdir(parents=True, exist_ok=True)
for console, (name, folders) in CONSOLES.items():
    roms = collections.defaultdict(dict)
    for folder in folders:
        text = (source / folder / f"{name}.dat").read_text(encoding="utf-8")
        for block in text.split("\ngame (")[1:]:
            title = re.search(r'^\s*(?:name|comment) "(.*)"$', block, re.M)
            if not title:
                continue
            found = re.search(r"crc ([0-9A-Fa-f]{8})", block)
            rom = roms[found[1].upper() if found else title[1]]
            rom.setdefault("title", title[1])
            for key in ("releaseyear", "releasemonth"):
                value = re.search(rf'^\s*{key} "?(\d+)"?', block, re.M)
                if value:
                    rom.setdefault(key, int(value[1]))
            serial = re.search(r'^\s*serial "([^"]+)"', block, re.M)
            if serial:
                rom["serial"] = serial[1]

    # The last letter of a serial is the region, the others are the game. Where one region has no date, another helps.
    by_game = {}
    for rom in roms.values():
        if "releaseyear" in rom and "serial" in rom:
            date = rom["releaseyear"], rom.get("releasemonth", 0)
            by_game[rom["serial"][:-1]] = min(date, by_game.get(rom["serial"][:-1], date))
    for rom in roms.values():
        if "releaseyear" not in rom and rom.get("serial", " ")[:-1] in by_game:
            rom["releaseyear"], rom["releasemonth"] = by_game[rom["serial"][:-1]]

    titles = collections.defaultdict(dict)
    for rom in roms.values():
        year, month = rom.get("releaseyear", 0), rom.get("releasemonth", 0)
        key = simplify(rom["title"])
        if not 1989 <= year <= 2025 or not key:
            continue
        where, date = region(rom["title"]), year * 100 + (month if 1 <= month <= 12 else 0)
        known = titles[key].get(where)
        # Later revisions of a game are still the same game.
        better = known is None or (date // 100, date % 100 or 13) < (known // 100, known % 100 or 13)
        if better:
            titles[key][where] = date
    if console in ("nds", "3ds"):
        # An American date long after the European one is the budget edition, not the release.
        for dates in titles.values():
            if "U" in dates and "E" in dates:
                months = [dates[w] // 100 * 12 + dates[w] % 100 for w in "UE"]
                if months[0] - months[1] > 6:
                    dates["U"] = dates["E"]
    for key, date in CORRECTIONS.get(console, {}).items():
        assert key in titles, key
        titles[key]["U"] = date
    lines = ["%s\t%s" % (key, ",".join(w + str(d) for w, d in sorted(dates.items()))) for key, dates in sorted(titles.items())]
    (target / f"{console}.tsv").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(console, len(lines))

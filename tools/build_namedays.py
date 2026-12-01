"""
Builds app/src/main/assets/namedays.json from www.eortologio.gr.

The site publishes one table per month for the *current* year. Fixed namedays are
stored as month/day. Movable ones (marked with (*) on the site) are converted to a
rule so the app can compute them for any year:
  f = fixed (m, d)
  e = Orthodox Easter + offset (o)
  g = St George  (23 Apr, or Easter Monday if Easter falls after 23 Apr)
  k = St Mark    (25 Apr, or Easter Tuesday if Easter falls after 23 Apr)
  c = Chloe      (first Sunday on/after 13 Feb)
  p = Forefathers' Sunday (first Sunday on/after 11 Dec)

Usage:  python tools/build_namedays.py [--cache DIR]
Source credit: www.eortologio.gr (shown in the app's About section).
"""
import argparse
import datetime as dt
import html
import json
import os
import re
import sys
import urllib.request

BASE = "https://www.eortologio.gr/data/eortes/"
MONTH_PAGES = ["january", "february", "march", "april", "may", "june", "july",
               "august", "september", "october", "november", "december"]
GEN_MONTHS = {"Ιανουαρίου": 1, "Φεβρουαρίου": 2, "Μαρτίου": 3, "Απριλίου": 4, "Μαΐου": 5,
              "Μαίου": 5, "Μαιου": 5, "Ιουνίου": 6, "Ιουλίου": 7, "Αυγούστου": 8,
              "Σεπτεμβρίου": 9, "Οκτωβρίου": 10, "Νοεμβρίου": 11, "Δεκεμβρίου": 12}

# Rows that are feasts/notes rather than personal names.
NON_NAME_MARKERS = ["ΜΕΓΑΛΗ", "ΜΕΓΑΛΟ", "ΚΥΡΙΑΚΗ ΤΟΥ", "ΚΥΡΙΑΚΗ ΤΩΝ", "ΚΥΡΙΑΚΗ ΤΗΣ",
                    "ΑΓΙΟ ΠΑΣΧΑ", "ΠΑΣΧΑ ΚΑΘΟΛΙΚΩΝ", "ΠΡΟΣΟΧΗ", "ΚΑΛΗ ΧΡΟΝΙΑ", "δεν υπάρχει",
                    "ΨΥΧΟΣΑΒΒΑΤΟ", "ΚΑΘΑΡΑ", "ΤΣΙΚΝΟΠΕΜΠΤΗ", "ΑΠΟΚΡΕΩ", "ΤΥΡΟΦΑΓΟΥ", "ΤΕΛΩΝΟΥ",
                    "ΠΕΝΤΗΚΟΣΤΗ", "ΑΓΙΩΝ ΠΑΝΤΩΝ", "ΔΙΑΚΑΙΝΗΣΙΜΟΥ", "ΑΝΑΛΗΨΗ", "ΠΑΡΑΛΥΤΟΥ",
                    "ΣΑΜΑΡΕΙΤΙΔΟΣ", "ΜΑΝΤΑΜΑΔΟΥ", "ΗΜΕΡΑ ΤΗΣ", "ΗΜΕΡΑ ΤΟΥ", "ΜΝΗΜΗ", "Μνήμη",
                    "ΑΓΙΟΥ ΠΝΕΥΜΑΤΟΣ", "ΓΕΝΝΗΣΗ", "Γενέθλιον", "Επέτειος", "ΝΗΠΙΑ", "ΙΕΡΑΡΧΩΝ"]


def orthodox_easter(year: int) -> dt.date:
    a, b, c = year % 4, year % 7, year % 19
    d = (19 * c + 15) % 30
    e = (2 * a + 4 * b - d + 34) % 7
    month = (d + e + 114) // 31
    day = (d + e + 114) % 31 + 1
    return dt.date(year, month, day) + dt.timedelta(days=13)  # Julian -> Gregorian (1900-2099)


def fetch(name: str, cache: str | None) -> str:
    if cache:
        p = os.path.join(cache, name + ".html")
        if os.path.exists(p):
            return open(p, encoding="utf-8").read()
    req = urllib.request.Request(BASE + f"eortes_{name}.php", headers={"User-Agent": "Mozilla/5.0"})
    with urllib.request.urlopen(req, timeout=30) as r:
        text = r.read().decode("utf-8")
    if cache:
        os.makedirs(cache, exist_ok=True)
        open(os.path.join(cache, name + ".html"), "w", encoding="utf-8").write(text)
    return text


def rows_of(page: str):
    for tr in re.findall(r"<tr>(.*?)</tr>", page, flags=re.S):
        tds = [html.unescape(re.sub(r"<[^>]+>", "", x)).strip()
               for x in re.findall(r"<td[^>]*>(.*?)</td>", tr, flags=re.S)]
        if len(tds) >= 3:
            yield tds[0], tds[1], tds[2]


def paren_groups(s: str):
    groups, depth, start = [], 0, None
    for i, ch in enumerate(s):
        if ch == "(":
            if depth == 0:
                start = i + 1
            depth += 1
        elif ch == ")" and depth:
            depth -= 1
            if depth == 0:
                groups.append(s[start:i])
    return groups


def parse_names(cell: str):
    head = cell.split("(")[0].strip()
    movable = "*" in cell
    if cell.count("(") > cell.count(")"):
        cell += ")"  # a few rows on the site miss the closing parenthesis
    variants = ""
    tail = cell[cell.rfind(")") + 1:].strip()
    if "," in tail:
        variants = tail  # e.g. "ΔΕΣΠΟΙΝΑ (1) (note) Δέσποινα, Δέσπω, ..."
    else:
        for g in paren_groups(cell):
            if re.fullmatch(r"[\s*\d]*", g):
                continue  # numbering like (1), (*), (2*)
            variants = g  # keep last descriptive group
    names = []
    if variants:
        for part in re.split(r"[,.]", variants):
            part = part.split(" - ")[0].split("-")[0].strip()
            if part and part not in names and not re.search(r"\s", part):
                names.append(part)
    return head, movable, names


def strip_accents(s: str) -> str:
    import unicodedata
    return "".join(c for c in unicodedata.normalize("NFD", s) if unicodedata.category(c) != "Mn")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--cache")
    ap.add_argument("--out", default=os.path.join(os.path.dirname(__file__), "..", "app", "src",
                                                  "main", "assets", "namedays.json"))
    args = ap.parse_args()

    entries, skipped = [], []
    for month, page_name in enumerate(MONTH_PAGES, start=1):
        for cell, day, month_txt in rows_of(fetch(page_name, args.cache)):
            # Trust the page's month: the site has the odd typo in the month column.
            if not day.isdigit() or month_txt not in GEN_MONTHS:
                continue
            head, movable, names = parse_names(cell)
            if any(m in cell.split("(")[0] for m in NON_NAME_MARKERS) or not names:
                skipped.append(f"{day}/{month} {cell[:70]}")
                continue
            if not movable:
                rule = {"r": "f", "m": month, "d": int(day)}
            elif "ΓΕΩΡΓ" in head:
                rule = {"r": "g"}
            elif head.startswith("ΜΑΡΚΟΣ"):
                rule = {"r": "k"}
            elif head.startswith("ΧΛΟΗ"):
                rule = {"r": "c"}
            elif month == 12:
                rule = {"r": "p"}
            else:
                # The site's tables are for the current year.
                year_date = dt.date(dt.date.today().year, month, int(day))
                rule = {"r": "e", "o": (year_date - orthodox_easter(year_date.year)).days}
            # Display name: first accented variant, else title-cased headword.
            title = next((n for n in names if strip_accents(n) != n), names[0])
            entries.append({"t": title, "n": names, **rule})

    # Merge duplicates (same rule + same title).
    merged, seen = [], {}
    for e in entries:
        key = (e["t"], e["r"], e.get("m"), e.get("d"), e.get("o"))
        if key in seen:
            for n in e["n"]:
                if n not in seen[key]["n"]:
                    seen[key]["n"].append(n)
        else:
            seen[key] = e
            merged.append(e)
    for i, e in enumerate(merged, start=1):
        e["id"] = i

    no_nameday = []
    for cell, _, _ in rows_of(fetch("no_name_day", args.cache)):
        _, _, names = parse_names(cell)
        no_nameday.extend(n for n in names if n not in no_nameday)

    data = {"source": "www.eortologio.gr", "generated": dt.date.today().isoformat(),
            "entries": [{"id": e.pop("id"), **e} for e in merged], "noNameday": no_nameday}
    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    with open(args.out, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))

    sys.stdout.reconfigure(encoding="utf-8")
    print(f"entries={len(merged)} noNameday={len(no_nameday)} skipped={len(skipped)}")
    for s in skipped:
        print("  skipped:", s)
    for e in merged:
        if e["r"] != "f":
            print("  movable:", e["r"], e.get("o", ""), e["t"], e["n"][:4])


if __name__ == "__main__":
    main()

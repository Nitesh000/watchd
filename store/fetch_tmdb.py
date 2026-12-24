"""Looks up real TMDB poster and backdrop paths for the screenshot tests' sample titles.

Writes app/src/test/resources/screenshots/tmdb.json (kept out of git), which SampleMedia in
ScreenshotTest.kt reads. Needs TMDB_READ_TOKEN (a TMDB API read access token) in the environment.
Run by the store-graphics workflow; keep the titles in step with SampleMedia.
"""
import json
import os
import pathlib
import urllib.parse
import urllib.request

MOVIES = [
    ("Dune: Part Two", 2024), ("Oppenheimer", 2023), ("Past Lives", 2023), ("Interstellar", 2014),
    ("Spider-Man: Across the Spider-Verse", 2023), ("Parasite", 2019), ("The Batman", 2022),
    ("Everything Everywhere All at Once", 2022), ("Arrival", 2016), ("Whiplash", 2014),
]
SHOWS = ["Severance", "The Bear", "Shōgun", "Andor", "Slow Horses", "The Last of Us"]
OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/test/resources/screenshots/tmdb.json"


def search(kind, query, year=None):
    params = {"query": query, "include_adult": "false"}
    if year:
        params["year" if kind == "movie" else "first_air_date_year"] = str(year)
    url = f"https://api.themoviedb.org/3/search/{kind}?" + urllib.parse.urlencode(params)
    request = urllib.request.Request(url, headers={
        "Authorization": "Bearer " + os.environ["TMDB_READ_TOKEN"],
        "Accept": "application/json",
    })
    with urllib.request.urlopen(request, timeout=20) as response:
        results = json.load(response).get("results", [])
    return results[0] if results else None


def main():
    paths = {}
    for title, year in MOVIES:
        hit = search("movie", title, year)
        if hit:
            paths[title] = {"poster": hit.get("poster_path"), "backdrop": hit.get("backdrop_path")}
    for title in SHOWS:
        hit = search("tv", title)
        if hit:
            paths[title] = {"poster": hit.get("poster_path"), "backdrop": hit.get("backdrop_path")}
    missing = [t for t, _ in MOVIES if t not in paths] + [t for t in SHOWS if t not in paths]
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(paths, ensure_ascii=False, indent=2))
    print(f"wrote {OUT} with {len(paths)} titles" + (f"; not found: {missing}" if missing else ""))


if __name__ == "__main__":
    main()

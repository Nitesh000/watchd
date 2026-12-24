"""Copies the screenshot-test renders used in the store graphics into store/screens.

Each render in app/screenshots is cropped to one phone screen (1233 x 2742) and saved as JPEG.
The profile header is never used: its sample data has a real name in it.
"""
import pathlib
from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
SCREENS = {
    "01_up_next": "continue",
    "02_movies_tv": "movies_home",
    "03_anime": "anime_home",
    "04_anilist_lists": "anilist_lists",
    "05_stats": "server_stats",
    "06_community": "social_feed",
    "07_discussions": "discussion_thread",
    "08_make_it_yours": "appearance_pickers",
}

for out, render in SCREENS.items():
    image = Image.open(ROOT / "app/screenshots" / f"{render}.png").convert("RGB").crop((0, 0, 1233, 2742))
    image.save(ROOT / "store/screens" / f"{out}.jpg", quality=90, optimize=True)
    print("wrote", out)

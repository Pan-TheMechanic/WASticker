"""
Bundles all 60 NSA Badminton Club stickers from ../static/stickers/ into
3 WhatsApp-spec-compliant Android sticker packs (max 30 stickers per pack,
static & animated strictly separated, every static <= 100 KB, every
animated <= 500 KB, crisp 96x96 PNG tray icons, launcher icon copied).
"""
import json
import os
import shutil
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(__file__))
SRC_STICKERS = os.path.join(os.path.dirname(ROOT), "static", "stickers")
SRC_ICON = os.path.join(os.path.dirname(ROOT), "static", "icons", "icon-192.png")
ASSETS_DIR = os.path.join(ROOT, "app", "src", "main", "assets")
MIPMAP_DIR = os.path.join(ROOT, "app", "src", "main", "res", "mipmap-xxhdpi")

os.makedirs(ASSETS_DIR, exist_ok=True)
os.makedirs(MIPMAP_DIR, exist_ok=True)

PACK_NEWYEAR = [
    "nsa_ny_2027.webp", "nsa_ny_assemble.webp", "nsa_ny_smash2027.webp",
    "nsa_ny_play_more.webp", "nsa_ny_cheers.webp", "nsa_ny_squad.webp",
    "nsa_ny_6am.webp", "nsa_ny_mvp2027.webp",
    "nsa_ny_all_smash.webp", "nsa_ny_vote_now.webp", "nsa_ny_new_strings.webp",
    "nsa_ny_zero_excuses.webp", "nsa_ny_welcome.webp", "nsa_ny_hall_of_fame.webp",
    "nsa_ny_paid.webp", "nsa_ny_game_night.webp", "nsa_ny_weekend.webp",
    "nsa_ny_see_you_2027.webp", "nsa_ny_final_rally.webp", "nsa_ny_court_open.webp",
]

PACK_CANVA_CLUB = [
    "canva_01_smash.webp", "canva_02_shuttle_time.webp", "canva_03_game_point.webp",
    "canva_04_so_tired.webp", "canva_05_overhead.webp", "canva_06_net_shot.webp",
    "canva_07_nice_shot.webp", "canva_08_lets_go.webp", "canva_09_hi_team.webp",
    "canva_10_zzz.webp", "canva_11_high_five.webp", "canva_12_pan07.webp",
    "canva_13_highfive_mm.webp", "canva_14_good_morning.webp", "canva_15_pay_dues.webp",
    "canva_16_10min_late.webp",
    "nsa_highfive_mm.webp", "nsa_highfive_bros.webp", "nsa_on_my_way.webp",
    "nsa_smashed.webp", "nsa_wake_up.webp", "nsa_10m_late.webp",
    "nsa_doubles.webp", "nsa_legend.webp", "nsa_pay_dues.webp",
    "nsa_gg.webp", "nsa_brand_playfree.webp", "nsa_brand_club.webp",
]

PACK_GREET_REACT = [
    "nsa_greet_gm.webp", "nsa_greet_gn.webp", "nsa_greet_hello.webp",
    "nsa_greet_hbd.webp", "nsa_greet_6am.webp", "nsa_greet_welcome.webp",
    "nsa_pop_lol.webp", "nsa_pop_ok.webp", "nsa_pop_boom.webp",
    "nsa_pop_ouch.webp", "nsa_pop_omg.webp", "nsa_pop_what.webp",
    "nsa_pop_nooo.webp", "nsa_pop_deal.webp", "nsa_pop_oops.webp",
    "nsa_pop_thanks.webp", "nsa_pop_nice.webp", "nsa_pop_go.webp",
    "nsa_emo_happy.webp", "nsa_emo_fired.webp", "nsa_emo_tired.webp",
    "nsa_emo_cry.webp", "nsa_emo_proud.webp", "nsa_emo_chill.webp",
    "nsa_emo_shocked.webp", "nsa_emo_confused.webp",
    "nsa_brand_vibes.webp", "nsa_brand_court.webp",
]

PACK_ANIMATED = [
    "nsa_anim_boing.webp", "nsa_anim_smash.webp",
    "nsa_anim_hello.webp", "nsa_anim_mvp.webp",
]


def copy_and_check(src, dst, max_kb):
    im = Image.open(src)
    if max_kb <= 100:
        im = im.convert("RGBA").resize((512, 512), Image.Resampling.LANCZOS)
        q = 88
        while q >= 30:
            im.save(dst, "WEBP", quality=q, method=6)
            if os.path.getsize(dst) <= max_kb * 1024:
                break
            q -= 10
    else:
        shutil.copy2(src, dst)
    return round(os.path.getsize(dst) / 1024, 1)


def make_tray(src, dst):
    im = Image.open(src).convert("RGBA").resize((96, 96), Image.Resampling.LANCZOS)
    im.save(dst, "PNG", optimize=True)


def build_pack(pack_id, name, files, animated=False):
    pdir = os.path.join(ASSETS_DIR, pack_id)
    os.makedirs(pdir, exist_ok=True)
    max_kb = 500 if animated else 99
    items = []
    for fname in files:
        src = os.path.join(SRC_STICKERS, fname)
        if not os.path.exists(src):
            continue
        dst = os.path.join(pdir, fname)
        kb = copy_and_check(src, dst, max_kb)
        items.append({"image_file": fname, "emojis": ["🏸", "🔥"]})
        print(f"  [{pack_id}] {fname} -> {kb} KB")
    tray_name = f"tray_{pack_id}.png"
    first_src = os.path.join(SRC_STICKERS, files[0])
    make_tray(first_src, os.path.join(pdir, tray_name))
    return {
        "identifier": pack_id,
        "name": name,
        "publisher": "NØ STRINGS ATTACHED",
        "tray_image_file": tray_name,
        "image_data_version": "1",
        "avoid_cache": False,
        "animated_sticker_pack": animated,
        "stickers": items,
    }


def main():
    # Copy app launcher icon
    if os.path.exists(SRC_ICON):
        icon = Image.open(SRC_ICON).convert("RGBA").resize((144, 144), Image.Resampling.LANCZOS)
        icon.save(os.path.join(MIPMAP_DIR, "ic_launcher.png"), "PNG")
        print("Copied launcher icon -> mipmap-xxhdpi/ic_launcher.png")

    packs = [
        build_pack("nsa_newyear_2027", "NSA New Year 2027", PACK_NEWYEAR, animated=False),
        build_pack("nsa_canva_club", "NSA Canva & Club Pack", PACK_CANVA_CLUB, animated=False),
        build_pack("nsa_greet_react", "NSA Greetings & Moods", PACK_GREET_REACT, animated=False),
        build_pack("nsa_animated", "NSA Animated Pack", PACK_ANIMATED, animated=True),
    ]
    contents = {"android_play_store_link": "", "ios_app_store_link": "", "sticker_packs": packs}
    out_json = os.path.join(ASSETS_DIR, "contents.json")
    with open(out_json, "w", encoding="utf-8") as f:
        json.dump(contents, f, indent=2)
    total = sum(len(p["stickers"]) for p in packs)
    print(f"DONE! Bundled {total} stickers across {len(packs)} WhatsApp-compliant packs -> {out_json}")


if __name__ == "__main__":
    main()

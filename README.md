# 🏸 NSA Stickers — Free Zero-Ad WhatsApp Sticker App

100% free, zero-ad, zero-paywall native Android app for **NØ STRINGS ATTACHED Badminton Club**.

## What's Inside
- **3 Pre-Bundled WhatsApp-Compliant Packs (60 Stickers Total):**
  1. **NSA Canva & Club Pack** (`28` static stickers — all 16 Canva stickers + M+M High Five + club classics)
  2. **NSA Greetings & Moods** (`28` static stickers — Greetings, Comic Pop bursts, Emotional reactions)
  3. **NSA Animated Pack** (`4` animated WebP stickers)
- **Built-in Native Sticker Creator & Customizer Studio (`+ Create`):**
  - Customize **ANY** existing sticker (tap any sticker → **Customize**) OR pick a **Gallery Photo** OR start blank
  - Add draggable **Name + Jersey `#` Pill Badge** (`PAN 07`, etc.) with color swatches
  - Add draggable **Bold Outlined Text** & **Emoji Stamps**
  - Toggle **White Die-Cut Outline** on/off
  - Save straight into **`My Custom NSA Pack`** and add to WhatsApp in 1 tap!

## Build the APK Automatically via GitHub Actions (No Android Studio Needed!)
Repository: `https://github.com/Pan-TheMechanic/WASticker.git`

1. Inside `nsa-stickers-app/`, run:
   ```powershell
   git init
   git add .
   git commit -m "Initial NSA Stickers Android app"
   git branch -M main
   git remote add origin https://github.com/Pan-TheMechanic/WASticker.git
   git push -u origin main
   ```
3. Open your repo on GitHub → **Actions** tab → click the latest **Build NSA Stickers APK** run → download **`NSA-Stickers-APK`**.
4. Unzip and install **`app-debug.apk`** on Android → tap **`Add to WhatsApp`**!

## Re-Syncing Stickers Later
Whenever you add new stickers to `../static/stickers/`, run:
```powershell
python scripts/pack_assets.py
```
Then push to GitHub to automatically build an updated APK.

#!/usr/bin/env bash
# Turns downloaded songs (mp3 or wav) into the .ogg files Minecraft needs and puts them in the mod.
# Run:  bash tools/add_music.sh /folder/with/the/songs
# The folder must hold: opening_theme, main_theme, north_pole, candy_kingdom, coal_realm, krampus (each as .mp3 or .wav).
# opening_theme plays on the title screen and is the first song in the Snow Globe hub; after it, the hub
# shuffles opening_theme and main_theme (see HubMusic.java).
# If you change opening_theme or main_theme, also set their lengths in HubMusic.java (this script prints them).
# To swap a song, replace its file there and run this again, then rebuild the mod with "gradle build".
# If you change the boss song, also set BOSS_SONG_TICKS in Krampus.java to its length in seconds times 20.
set -euo pipefail
SRC="${1:?give the folder that holds the songs}"
OUT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/src/main/resources/assets/millionxmas/sounds/music"
# ---------------- settings you can change ----------------
LOUDNESS=-19      # overall loudness target (LUFS). Vanilla music is quiet; a bigger number (like -16) is louder.
QUALITY=3         # Vorbis quality 0 to 10. 3 is about 110 kbps and keeps the mod file small.
FADE_OUT=3        # seconds of fade at the end, so no song stops suddenly.
# ---------------------------------------------------------
mkdir -p "$OUT"
for name in opening_theme main_theme north_pole candy_kingdom coal_realm krampus; do
  in=""
  for ext in mp3 wav; do [ -f "$SRC/$name.$ext" ] && in="$SRC/$name.$ext"; done
  [ -n "$in" ] || { echo "missing: $SRC/$name.mp3"; exit 1; }
  len=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$in")
  start=$(python3 -c "print(max(0.0, $len - $FADE_OUT))")
  ffmpeg -hide_banner -loglevel error -y -i "$in" -vn -map_metadata -1 \
    -af "loudnorm=I=$LOUDNESS:TP=-1.5:LRA=11,afade=t=in:st=0:d=0.3,afade=t=out:st=$start:d=$FADE_OUT" \
    -ar 44100 -ac 2 -c:a libvorbis -q:a "$QUALITY" "$OUT/$name.ogg"
  printf '%-14s %6.1f s  %5d KB\n' "$name" "$len" "$(( $(stat -c %s "$OUT/$name.ogg") / 1024 ))"
done
# One second of silence. The hub's own "biome music" is this silent clip, so the game's normal music stays
# quiet there and HubMusic.java can choose the songs itself.
ffmpeg -hide_banner -loglevel error -y -f lavfi -i anullsrc=r=44100:cl=stereo -t 1 -c:a libvorbis -q:a 0 "$OUT/hub_quiet.ogg"
echo "hub_quiet      (1 second of silence)"

#!/usr/bin/env python3
"""Draws pictures of the generated worlds from the self test's CSV files, so they can be checked by eye."""
import sys, csv, collections
from PIL import Image
COL = {
 'millionxmas:candy_cane_block': (216, 35, 42), 'millionxmas:frosting_block': (251, 247, 242), 'millionxmas:gingerbread_block': (169, 104, 47),
 'millionxmas:chocolate_block': (90, 52, 24), 'millionxmas:gumdrop_block_red': (226, 58, 90), 'millionxmas:gumdrop_block_green': (63, 196, 90),
 'millionxmas:holly_leaves': (20, 120, 40), 'millionxmas:coal_stone': (45, 45, 52), 'millionxmas:star_ore': (255, 228, 92), 'millionxmas:home_globe': (0, 255, 255),
 'millionxmas:gumdrop_ore': (255, 79, 139), 'millionxmas:peppermint_ore': (255, 120, 120),
 'minecraft:water': (60, 90, 200), 'minecraft:ice': (150, 190, 255), 'minecraft:snow': (245, 250, 255), 'minecraft:snow_block': (240, 245, 255), 'minecraft:grass_block': (110, 160, 90),
 'minecraft:spruce_leaves': (50, 90, 60), 'minecraft:spruce_log': (90, 60, 30), 'minecraft:stone': (125, 125, 125), 'minecraft:lava': (255, 120, 20), 'minecraft:glowstone': (255, 220, 120),
 'minecraft:blackstone': (30, 26, 34), 'minecraft:coal_block': (10, 10, 10), 'minecraft:packed_ice': (140, 180, 250), 'minecraft:polished_blackstone': (70, 66, 80),
 'minecraft:lantern': (255, 200, 80), 'minecraft:glass': (200, 235, 255), 'minecraft:dark_oak_planks': (66, 43, 20), 'minecraft:spruce_planks': (114, 84, 48),
 'minecraft:bricks': (150, 90, 75), 'minecraft:gold_block': (250, 220, 60), 'minecraft:bedrock': (60, 60, 60), 'minecraft:gravel': (130, 125, 120), 'minecraft:dirt': (134, 96, 67),
 'minecraft:podzol': (100, 70, 40), 'minecraft:coarse_dirt': (120, 85, 60), 'minecraft:andesite': (135, 135, 135), 'minecraft:powder_snow': (250, 250, 255),
}
def col(b):
    if b in COL: return COL[b]
    h = hash(b)
    return (80 + h % 120, 80 + (h >> 8) % 120, 80 + (h >> 16) % 120)

for name in sys.argv[1:]:
    rows = list(csv.reader(open(f'selftest_{name}.csv')))
    if name == 'hub':
        pts = [(int(x), int(y), int(z), b) for x, y, z, b in rows]
        # top view and a side cut through the middle
        top = {}
        for x, y, z, b in pts:
            if b == 'minecraft:glass': continue
            if (x, z) not in top or y > top[(x, z)][0]: top[(x, z)] = (y, b)
        img = Image.new('RGB', (81, 81), (0, 0, 0))
        for (x, z), (y, b) in top.items():
            c = col(b); f = 0.7 + min(0.3, (y - 60) / 80)
            img.putpixel((x + 40, z + 40), tuple(int(v * f) for v in c))
        img.resize((81 * 8, 81 * 8), Image.NEAREST).save('/tmp/mx_hub_top.png')
        side = Image.new('RGB', (81, 50), (10, 10, 30))
        for x, y, z, b in sorted(pts, key=lambda p: -p[2]):
            if z < 0: continue
            if b == 'minecraft:glass' and z != 0: continue
            side.putpixel((x + 40, 49 - (y - 55)), col(b))
        side.resize((81 * 8, 50 * 8), Image.NEAREST).save('/tmp/mx_hub_side.png')
        print('hub blocks', len(pts), collections.Counter(b for *_, b in pts).most_common(12))
    else:
        pts = [(int(x), int(z), int(y), b) for x, z, y, b in rows]
        n = int(len(pts) ** 0.5)
        ys = [p[2] for p in pts]
        img = Image.new('RGB', (n, n))
        for x, z, y, b in pts:
            c = col(b); f = 0.6 + 0.4 * (y - min(ys)) / max(1, max(ys) - min(ys))
            img.putpixel((x + n // 2, z + n // 2), tuple(int(v * f) for v in c))
        img.resize((n * 6, n * 6), Image.NEAREST).save(f'/tmp/mx_{name}.png')
        print(name, 'height', min(ys), max(ys), collections.Counter(b for *_, b in pts).most_common(8))

#!/usr/bin/env python3
"""Draws every texture of the mod as 16x16 pixel art and saves the PNG files.
Run:  python3 tools/gen_textures.py
Each sprite is written as 16 rows of 16 letters. Each letter is a colour from the palette next to it.
'.' always means see-through."""
import os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'millionxmas')
ITEM_DIR = os.path.join(ROOT, 'textures', 'item')
BLOCK_DIR = os.path.join(ROOT, 'textures', 'block')
os.makedirs(ITEM_DIR, exist_ok=True)
os.makedirs(BLOCK_DIR, exist_ok=True)


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def sprite(rows, palette):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    assert len(rows) == 16, len(rows)
    for y, row in enumerate(rows):
        assert len(row) == 16, (y, row, len(row))
        for x, ch in enumerate(row):
            if ch != '.':
                img.putpixel((x, y), hexc(palette[ch]))
    return img


def shade(c, f):
    return (max(0, min(255, int(c[0] * f))), max(0, min(255, int(c[1] * f))), max(0, min(255, int(c[2] * f))), c[3])


def noisy(base, spread, seed):
    """A full block texture: one colour with a little random light/dark grain."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16))
    b = hexc(base)
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), shade(b, 1.0 + (rnd.random() - 0.5) * spread))
    return img


def dots(img, colors, count, seed, size=1):
    rnd = random.Random(seed)
    for _ in range(count):
        x, y = rnd.randrange(16), rnd.randrange(16)
        c = hexc(rnd.choice(colors))
        for dx in range(size):
            for dy in range(size):
                img.putpixel(((x + dx) % 16, (y + dy) % 16), c)
    return img


def ore(base_img, colors, seed):
    """Puts vanilla-style ore blobs on a stone-like base."""
    rnd = random.Random(seed)
    spots = [(3, 3), (10, 2), (6, 8), (12, 10), (2, 12), (9, 13)]
    for (cx, cy) in spots:
        c = hexc(colors[rnd.randrange(len(colors))])
        for (dx, dy) in [(0, 0), (1, 0), (0, 1), (1, 1), (2, 1), (-1, 0)]:
            if rnd.random() < 0.8:
                x, y = (cx + dx) % 16, (cy + dy) % 16
                base_img.putpixel((x, y), shade(c, 1.0 if (dx + dy) % 2 == 0 else 0.8))
        base_img.putpixel(((cx) % 16, (cy) % 16), shade(c, 1.25))
    return base_img


def save(img, folder, name):
    img.save(os.path.join(folder, name + '.png'))


# ============================== BLOCKS ==============================

# Candy cane block: diagonal red and white stripes.
img = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16):
        band = ((x + y) // 4) % 2
        c = hexc('#d8232a') if band == 0 else hexc('#f7f4ee')
        if (x + y) % 4 == 0:
            c = shade(c, 0.88)
        img.putpixel((x, y), c)
save(img, BLOCK_DIR, 'candy_cane_block')

STONE = '#7d7d7d'
save(ore(noisy(STONE, 0.18, 1), ['#e8323c', '#ffffff', '#e8323c'], 11), BLOCK_DIR, 'peppermint_ore')

img = noisy('#1f6b2c', 0.45, 2)
dots(img, ['#0f4a1c', '#2f8a3c'], 40, 21)
dots(img, ['#e0202a'], 7, 22, size=2)
save(img, BLOCK_DIR, 'holly_leaves')

GINGER = '#a9682f'
img = noisy(GINGER, 0.14, 3)
dots(img, ['#8a5223', '#bd7a3c'], 28, 31)
save(img, BLOCK_DIR, 'gingerbread_block')

img = noisy('#fbf7f2', 0.05, 4)
dots(img, ['#ff7eb6', '#7ecbff', '#ffe066', '#9be07a', '#c79bff'], 18, 41)
save(img, BLOCK_DIR, 'frosting_block')

img = noisy('#5a3418', 0.10, 5)
for y in range(16):
    for x in range(16):
        if x % 8 == 0 or y % 8 == 0:
            img.putpixel((x, y), hexc('#3d220e'))
        elif x % 8 == 1 or y % 8 == 1:
            img.putpixel((x, y), hexc('#74482a'))
save(img, BLOCK_DIR, 'chocolate_block')

img = noisy(GINGER, 0.14, 6)
dots(img, ['#8a5223'], 14, 61)
save(ore(img, ['#ff4f8b', '#4fd16a', '#ffd23f', '#a05cff'], 62), BLOCK_DIR, 'gumdrop_ore')

for name, base in (('gumdrop_block_red', '#e23a5a'), ('gumdrop_block_green', '#3fc45a')):
    img = noisy(base, 0.10, 7)
    for y in range(16):
        for x in range(16):
            if x == 0 or y == 0:
                img.putpixel((x, y), shade(hexc(base), 1.25))
            if x == 15 or y == 15:
                img.putpixel((x, y), shade(hexc(base), 0.72))
    dots(img, ['#ffffff'], 16, 71 if 'red' in name else 72)
    save(img, BLOCK_DIR, name)

COAL = '#26262b'
img = noisy(COAL, 0.35, 8)
dots(img, ['#15151a', '#34343c'], 30, 81)
save(img, BLOCK_DIR, 'coal_stone')

img = noisy(COAL, 0.35, 9)
dots(img, ['#15151a'], 18, 91)
save(ore(img, ['#ffe45c', '#fff6c2', '#ffc93c'], 92), BLOCK_DIR, 'star_ore')

# ---- Santa's Workbench: red wood with a green and gold crafting grid on top ----
BENCH = {'R': '#b3222a', 'r': '#8f1820', 'd': '#5e0f15', 'g': '#2f8a3c', 'G': '#1f6b2c', 'y': '#f2c230', 'w': '#f4f4f0', 'b': '#8a5a2b', 'B': '#6b431d', 'k': '#2a1a10'}
save(sprite([
    'dddddddddddddddd',
    'dyyyyyyyyyyyyyyd',
    'dygGgyGgGygGgGyd',
    'dyGgGygGgyGgGgyd',
    'dygGgyGgGygGgGyd',
    'dyyyyyyyyyyyyyyd',
    'dyGgGygGgyGgGgyd',
    'dygGgyGgGygGgGyd',
    'dyGgGygGgyGgGgyd',
    'dyyyyyyyyyyyyyyd',
    'dygGgyGgGygGgGyd',
    'dyGgGygGgyGgGgyd',
    'dygGgyGgGygGgGyd',
    'dyyyyyyyyyyyyyyd',
    'dyyyyyyyyyyyyyyd',
    'dddddddddddddddd'], BENCH), BLOCK_DIR, 'santas_workbench_top')
save(sprite([
    'dddddddddddddddd',
    'yyyyyyyyyyyyyyyy',
    'RRRRRRRRRRRRRRRR',
    'RrRRRwwRRwwRRRrR',
    'RRRRwRRwwRRwRRRR',
    'RRRRwRRRRRRwRRRR',
    'RrRRRwRRRRwRRRrR',
    'RRRRRRwRRwRRRRRR',
    'RRRRRRRwwRRRRRRR',
    'rrrrrrrrrrrrrrrr',
    'bBbbbbbBbbbbbBbb',
    'bbbbBbbbbbBbbbbb',
    'kkkkkkkkkkkkkkkk',
    'bbBbbbbbBbbbbbbB',
    'bbbbbBbbbbbbBbbb',
    'BBBBBBBBBBBBBBBB'], BENCH), BLOCK_DIR, 'santas_workbench_side')
save(sprite(['bbBbbbbbBbbbbbbB', 'bbbbbBbbbbbbBbbb'] * 8, BENCH), BLOCK_DIR, 'santas_workbench_bottom')

# ---- machines: each has a side picture and a top picture ----
MACH = {
    'M': '#8f959c', 'm': '#70767d', 'd': '#3c4046', 'w': '#f4f4f0', 'r': '#d8232a', 'k': '#1c1d20',
    'g': '#2f8a3c', 'G': '#1f6b2c', 'y': '#f2c230', 'Y': '#c8961a', 'b': '#8a5a2b', 'B': '#6b431d',
    'R': '#a51a20', 'o': '#ffe680', 'p': '#c79bff',
}
save(sprite([
    'dddddddddddddddd',
    'dMMMMMMMMMMMMMMd',
    'dMrrwwrrwwrrwwMd',
    'dMwwrrwwrrwwrrMd',
    'dMMMMMMMMMMMMMMd',
    'dMkkkkkkkkkkkkMd',
    'dMkwmwmwmwmwmkMd',
    'dMkmwmwmwmwmwkMd',
    'dMkkkkkkkkkkkkMd',
    'dMMMMMMMMMMMMMMd',
    'dMmMMMMMMMMMMmMd',
    'dMMMMdddddMMMMMd',
    'dMMMMdkkkdMMMMMd',
    'dMmMMdddddMMMmMd',
    'dMMMMMMMMMMMMMMd',
    'dddddddddddddddd'], MACH), BLOCK_DIR, 'candy_crusher_side')
save(sprite([
    'dddddddddddddddd',
    'dMMMMMMMMMMMMMMd',
    'dMddddddddddddMd',
    'dMdkkkkkkkkkkdMd',
    'dMdkwkwkwkwkkdMd',
    'dMdkkkkkkkkkkdMd',
    'dMdkkwkwkwkwkdMd',
    'dMdkkkkkkkkkkdMd',
    'dMdkwkwkwkwkkdMd',
    'dMdkkkkkkkkkkdMd',
    'dMdkkwkwkwkwkdMd',
    'dMdkkkkkkkkkkdMd',
    'dMdkkkkkkkkkkdMd',
    'dMddddddddddddMd',
    'dMMMMMMMMMMMMMMd',
    'dddddddddddddddd'], MACH), BLOCK_DIR, 'candy_crusher_top')
save(sprite([
    'BBBBBBBBBBBBBBBB',
    'BggggggrrggggggB',
    'BgGggggrrggggGgB',
    'BggggggrrggggggB',
    'BggggyyrryyggggB',
    'BgggyggrrggygggB',
    'BggggyyrryyggggB',
    'BrrrrrrrrrrrrrrB',
    'BrrrrrrrrrrrrrrB',
    'BggggggrrggggggB',
    'BggggggrrggggggB',
    'BgGggggrrggggGgB',
    'BggggggrrggggggB',
    'BggggggrrggggggB',
    'BbbbbbbbbbbbbbbB',
    'BBBBBBBBBBBBBBBB'], MACH), BLOCK_DIR, 'gift_wrapper_side')
save(sprite([
    'BBBBBBBBBBBBBBBB',
    'BbbbbbbbbbbbbbbB',
    'BbwwwwwwwwwwwwbB',
    'BbwrwwrwwrwwrwbB',
    'BbwwwwwwwwwwwwbB',
    'BbwwrwwrwwrwwwbB',
    'BbwwwwwwwwwwwwbB',
    'BbwrwwrwwrwwrwbB',
    'BbwwwwwwwwwwwwbB',
    'BbwwrwwrwwrwwwbB',
    'BbwwwwwwwwwwwwbB',
    'BbwrwwrwwrwwrwbB',
    'BbwwwwwwwwwwwwbB',
    'BbbbbbbyybbbbbbB',
    'BbbbbbbyybbbbbbB',
    'BBBBBBBBBBBBBBBB'], MACH), BLOCK_DIR, 'gift_wrapper_top')
save(sprite([
    'RRRRRRRRRRRRRRRR',
    'RrrrrrrrrrrrrrrR',
    'RrwwwwwwwwwwwwrR',
    'RrrrrrrrrrrrrrrR',
    'RrrkkkkkkkkkkrrR',
    'RrrkkkkkkkkkkrrR',
    'RrrrrrrrrrrrrrrR',
    'RrrwwwwwwwwwwrrR',
    'RrrwRwwwwwwRwrrR',
    'RrrwwRwwwwRwwrrR',
    'RrrwwwRRRRwwwrrR',
    'RrrwwwwwwwwwwrrR',
    'RrrrrrrrrrrrrrrR',
    'RryrrrrrrrrrryrR',
    'RrrrrrrrrrrrrrrR',
    'RRRRRRRRRRRRRRRR'], MACH), BLOCK_DIR, 'santas_mailbox_side')
save(sprite([
    'RRRRRRRRRRRRRRRR',
    'RrrrrrrrrrrrrrrR',
    'RrwwwwwwwwwwwwrR',
    'RrwrrrrrrrrrrwrR',
    'RrwrrrrrrrrrrwrR',
    'RrwrrkkkkkkrrwrR',
    'RrwrrkkkkkkrrwrR',
    'RrwrrrrrrrrrrwrR',
    'RrwrrrrrrrrrrwrR',
    'RrwrryrrrryrrwrR',
    'RrwrrrrrrrrrrwrR',
    'RrwrrrrrrrrrrwrR',
    'RrwrrrrrrrrrrwrR',
    'RrwwwwwwwwwwwwrR',
    'RrrrrrrrrrrrrrrR',
    'RRRRRRRRRRRRRRRR'], MACH), BLOCK_DIR, 'santas_mailbox_top')
save(sprite([
    'YYYYYYYYYYYYYYYY',
    'YyyyyyyyyyyyyyyY',
    'YyoyyyyyyyyyyoyY',
    'YyyyyyyGGyyyyyyY',
    'YyyyyGGGGGGyyyyY',
    'YyyyGGyGGyyyyyyY',
    'YyyyGGyGGyyyyyyY',
    'YyyyyGGGGGyyyyyY',
    'YyyyyyyGGyGGyyyY',
    'YyyyyyyGGyGGyyyY',
    'YyyyGGGGGGGyyyyY',
    'YyyyyyyGGyyyyyyY',
    'YyoyyyyyyyyyyoyY',
    'YyyyyyyyyyyyyyyY',
    'YyyykkkkkkkkyyyY',
    'YYYYYYYYYYYYYYYY'], MACH), BLOCK_DIR, 'elf_bank_side')
save(sprite([
    'YYYYYYYYYYYYYYYY',
    'YyyyyyyyyyyyyyyY',
    'YyoyyyyyyyyyyoyY',
    'YyyyyyyyyyyyyyyY',
    'YyyyyyyyyyyyyyyY',
    'YyyyyyyyyyyyyyyY',
    'YyyykkkkkkkkyyyY',
    'YyyykkkkkkkkyyyY',
    'YyyyyyyyyyyyyyyY',
    'YyyyyyGGGGyyyyyY',
    'YyyyyGooooGyyyyY',
    'YyyyyGooooGyyyyY',
    'YyyyyyGGGGyyyyyY',
    'YyoyyyyyyyyyyoyY',
    'YyyyyyyyyyyyyyyY',
    'YYYYYYYYYYYYYYYY'], MACH), BLOCK_DIR, 'elf_bank_top')

# ---- travel globes: a glass ball picture on every side ----
GLOBE_FRAME = [
    'ffffffffffffffff',
    'fffff######fffff',
    'fff##aaaaaa##fff',
    'ff#aaaaaaaaaa#ff',
    'ff#aaaaaaaaaa#ff',
    'f#aaaaaaaaaaaa#f',
    'f#aaaaaaaaaaaa#f',
    'f#aaaaaaaaaaaa#f',
    'f#aaaaaaaaaaaa#f',
    'f#aaaaaaaaaaaa#f',
    'f#aaaaaaaaaaaa#f',
    'ff#aaaaaaaaaa#ff',
    'ff#aaaaaaaaaa#ff',
    'fff##aaaaaa##fff',
    'ffbbbbbbbbbbbbff',
    'fbbbbbbbbbbbbbbf',
]


def globe(frame_col, base_col, sky, scene):
    """scene: list of (x, y, colour) pixels drawn inside the glass."""
    pal = {'f': frame_col, '#': '#dff3ff', 'a': sky, 'b': base_col}
    img = sprite(GLOBE_FRAME, pal)
    for (x, y, c) in scene:
        img.putpixel((x, y), hexc(c))
    img.putpixel((4, 4), hexc('#ffffff'))
    img.putpixel((5, 3), hexc('#ffffff'))
    return img


snow = [(x, 12, '#ffffff') for x in range(3, 13)] + [(x, 11, '#ffffff') for x in range(2, 14)] + [(x, 10, '#ffffff') for x in range(5, 11)]
tree = [(8, 4, '#1f6b2c'), (7, 5, '#1f6b2c'), (8, 5, '#2f8a3c'), (9, 5, '#1f6b2c'), (6, 6, '#1f6b2c'), (7, 6, '#2f8a3c'), (8, 6, '#2f8a3c'), (9, 6, '#2f8a3c'),
        (10, 6, '#1f6b2c'), (7, 7, '#1f6b2c'), (8, 7, '#2f8a3c'), (9, 7, '#1f6b2c'), (6, 8, '#1f6b2c'), (7, 8, '#2f8a3c'), (8, 8, '#2f8a3c'), (9, 8, '#2f8a3c'), (10, 8, '#1f6b2c'),
        (8, 9, '#6b431d'), (8, 3, '#ffe45c')]
flakes = [(4, 7, '#ffffff'), (11, 4, '#ffffff'), (12, 8, '#ffffff'), (3, 9, '#ffffff'), (10, 9, '#ffffff'), (5, 5, '#ffffff')]
save(globe('#2d5f9e', '#8a5a2b', '#9fd2ff', snow + tree + flakes), BLOCK_DIR, 'north_pole_globe')

cane = [(7, 4, '#d8232a'), (8, 4, '#f7f4ee'), (9, 5, '#d8232a'), (9, 6, '#f7f4ee'), (6, 5, '#f7f4ee'), (6, 6, '#d8232a'), (9, 7, '#d8232a'), (9, 8, '#f7f4ee'), (9, 9, '#d8232a'), (9, 10, '#f7f4ee')]
candy_floor = [(x, 12, '#a9682f') for x in range(3, 13)] + [(x, 11, '#fbf7f2') for x in range(2, 14)]
drops = [(4, 10, '#e23a5a'), (5, 10, '#e23a5a'), (12, 10, '#3fc45a'), (11, 10, '#3fc45a'), (6, 9, '#ffd23f')]
save(globe('#c2408a', '#a9682f', '#ffc4e2', candy_floor + cane + drops), BLOCK_DIR, 'candy_globe')

coal_floor = [(x, 12, '#15151a') for x in range(3, 13)] + [(x, 11, '#26262b') for x in range(2, 14)] + [(x, 10, '#26262b') for x in range(4, 9)]
horns = [(6, 6, '#e8323c'), (10, 6, '#e8323c'), (6, 5, '#7a1017'), (10, 5, '#7a1017'), (5, 4, '#7a1017'), (11, 4, '#7a1017'), (7, 7, '#7a1017'), (8, 7, '#7a1017'), (9, 7, '#7a1017'),
         (7, 8, '#7a1017'), (9, 8, '#7a1017'), (8, 8, '#ffe45c'), (11, 10, '#ff8a1e'), (12, 9, '#ffc93c'), (11, 9, '#ff8a1e')]
save(globe('#3a1014', '#1c1d20', '#4a1c20', coal_floor + horns), BLOCK_DIR, 'coal_globe')

house = [(8, 5, '#d8232a'), (7, 6, '#d8232a'), (8, 6, '#d8232a'), (9, 6, '#d8232a'), (6, 7, '#d8232a'), (7, 7, '#d8232a'), (8, 7, '#d8232a'), (9, 7, '#d8232a'), (10, 7, '#d8232a'),
         (6, 8, '#f2dcb1'), (7, 8, '#f2dcb1'), (8, 8, '#f2dcb1'), (9, 8, '#f2dcb1'), (10, 8, '#f2dcb1'), (6, 9, '#f2dcb1'), (7, 9, '#6b431d'), (8, 9, '#f2dcb1'), (9, 9, '#ffe45c'), (10, 9, '#f2dcb1'),
         (6, 10, '#f2dcb1'), (7, 10, '#6b431d'), (8, 10, '#f2dcb1'), (9, 10, '#f2dcb1'), (10, 10, '#f2dcb1')]
save(globe('#2f8a3c', '#8a5a2b', '#bfe6ff', snow[:22] + house), BLOCK_DIR, 'home_globe')

# ============================== MONEY ==============================
# A tiny font for the numbers on the bills. Each glyph is 5 rows tall.
FONT = {
    '1': ['#', '#', '#', '#', '#'],
    '0': ['###', '#.#', '#.#', '#.#', '###'],
    'K': ['#.#', '#.#', '##.', '#.#', '#.#'],
    'M': ['#...#', '##.##', '#.#.#', '#...#', '#...#'],
}


def text(img, label, color, y0=6):
    width = sum(len(FONT[ch][0]) for ch in label) + (len(label) - 1)
    x = (16 - width) // 2
    for ch in label:
        g = FONT[ch]
        for ry, row in enumerate(g):
            for rx, px in enumerate(row):
                if px == '#':
                    img.putpixel((x + rx, y0 + ry), hexc(color))
        x += len(g[0]) + 1


COIN = [
    '................',
    '.....dddddd.....',
    '...ddyyyyyydd...',
    '..dyywwyyyyyyd..',
    '..dywyyyyyyyod..',
    '.dyywyyyyyyyood.',
    '.dyyyyyyyyyyood.',
    '.dyyyyyyyyyyood.',
    '.dyyyyyyyyyyood.',
    '.dyyyyyyyyyyood.',
    '.dyyyyyyyyyoood.',
    '..dyyyyyyyoood..',
    '..dyyyyyooooyd..',
    '...ddooooyydd...',
    '.....dddddd.....',
    '................',
]
img = sprite(COIN, {'d': '#8a5f0c', 'y': '#ffd94a', 'w': '#fff6c2', 'o': '#e0a51e'})
for y in range(5, 11):
    img.putpixel((8, y), hexc('#8a5f0c'))
img.putpixel((7, 6), hexc('#8a5f0c'))
img.putpixel((7, 10), hexc('#8a5f0c'))
img.putpixel((9, 10), hexc('#8a5f0c'))
save(img, ITEM_DIR, 'dollar_1')

BILL = [
    '................',
    '................',
    '................',
    'dddddddddddddddd',
    'dbbbbbbbbbbbbbbd',
    'dbllllllllllllbd',
    'dbllllllllllllbd',
    'dbllllllllllllbd',
    'dbllllllllllllbd',
    'dbllllllllllllbd',
    'dbllllllllllllbd',
    'dbbbbbbbbbbbbbbd',
    'dddddddddddddddd',
    '................',
    '................',
    '................',
]
BILLS = [  # file name, label, dark edge, band, paper, ink
    ('dollar_10', '10', '#2c5e2e', '#4f9a52', '#c9e8b5', '#1f4a21'),
    ('dollar_100', '100', '#1f5a3a', '#3fae74', '#b5ecd0', '#0f3a24'),
    ('dollar_1000', '1K', '#1f4a7a', '#4f8fd6', '#c2dcf7', '#12305a'),
    ('dollar_10000', '10K', '#4a2a7a', '#8f5fd6', '#dccaf7', '#2d1458'),
    ('dollar_100000', '100K', '#7a1f2a', '#d64f5f', '#f7cad0', '#58121c'),
    ('dollar_1000000', '1M', '#8a5f0c', '#ffd94a', '#fff6c2', '#6b4a05'),
]
for (name, label, edge, band, paper, ink) in BILLS:
    img = sprite(BILL, {'d': edge, 'b': band, 'l': paper})
    text(img, label, ink, y0=5)
    if name == 'dollar_1000000':
        for (x, y) in [(1, 1), (14, 2), (3, 14), (12, 14), (8, 1)]:
            img.putpixel((x, y), hexc('#fff6c2'))
    save(img, ITEM_DIR, name)

# ============================== OTHER ITEMS ==============================
P = {
    'r': '#d8232a', 'R': '#8f1218', 'w': '#f7f4ee', 'W': '#cfc9bd', 'g': '#2f8a3c', 'G': '#1f6b2c', 'b': '#a9682f', 'B': '#6b3d17', 'k': '#1c1d20',
    'y': '#ffd94a', 'Y': '#e0a51e', 'o': '#8a5f0c', 'p': '#ff4f8b', 'q': '#c2305f', 'c': '#9fd2ff', 'C': '#5a9ed6', 'n': '#8a5a2b', 'N': '#5a3818',
    's': '#fff6c2', 'v': '#a05cff', 'V': '#6a2fc4', 'e': '#3a3a42', 'E': '#26262b', 'f': '#f2c9a0', 'i': '#ffffff', 'd': '#4a4a4a',
}
ITEMS = {
    'candy_cane': [
        '................',
        '......RRRR......',
        '.....RrwwrR.....',
        '....RrwRRwrR....',
        '....RwR..RrR....',
        '....RrR..RwR....',
        '....RRR..RwR....',
        '.........RrR....',
        '.........RrR....',
        '.........RwR....',
        '.........RwR....',
        '.........RrR....',
        '.........RrR....',
        '.........RwR....',
        '.........RRR....',
        '................'],
    'peppermint': [
        '................',
        '................',
        '.....RRRRRR.....',
        '....RwwrrwwR....',
        '...RwwwrrwwrR...',
        '..RrrwwrwwrrrR..',
        '..RrrrwwwrrrwR..',
        '..RwwwwiiwwwwR..',
        '..RwwwwiiwwwwR..',
        '..RwrrrwwwrrrR..',
        '..RrrrwwrwwrrR..',
        '...RrwwrrwwwR...',
        '....RwwrrwwR....',
        '.....RRRRRR.....',
        '................',
        '................'],
    'holly_berries': [
        '................',
        '..GG........GG..',
        '.GggG......GggG.',
        '.GgggG....GgggG.',
        '..GgggG..GgggG..',
        '.GgggggGGgggggG.',
        '..GgggggggggG...',
        '...GGgRRRgGG....',
        '....RRrrrRRR....',
        '...RrirRRrirR...',
        '...RrrrRRrrrR...',
        '....RRRrrRRR....',
        '......RrirR.....',
        '......RrrrR.....',
        '.......RRR......',
        '................'],
    'wooden_toy': [
        '................',
        '................',
        '..........kk....',
        '..........kk....',
        '.....NNNN.nn....',
        '.....NccN.nn....',
        '..NNNNccNNnnNN..',
        '..NnnnnnnnnnnN..',
        '..NnrrrrrrrrnN..',
        '..NnnnnnnnnnnN..',
        '..NNNNNNNNNNNN..',
        '...kkk....kkk...',
        '..kdidk..kdidk..',
        '..kdddk..kdddk..',
        '...kkk....kkk...',
        '................'],
    'gumdrop': [
        '................',
        '................',
        '................',
        '......qqqq......',
        '....qqppppqq....',
        '...qppiippppq...',
        '...qpippppipq...',
        '..qpppppipppqq..',
        '..qpipppppppqq..',
        '..qpppppppipqq..',
        '..qppippppppqq..',
        '..qqppppppqqqq..',
        '...qqqqqqqqqq...',
        '................',
        '................',
        '................'],
    'gingerbread_man': [
        '................',
        '.....BBBBBB.....',
        '....BbbbbbbB....',
        '....BbibbibB....',
        '....BbbbbbbB....',
        '....BbiiiibB....',
        '..BBBBbbbbBBBB..',
        '.BbbbbbrrbbbbbB.',
        '.BiibbbbbbbbiiB.',
        '..BBBbbggbbBBB..',
        '....BbbbbbbB....',
        '....BbbBBbbB....',
        '...BbbB..BbbB...',
        '...BiiB..BiiB...',
        '...BBBB..BBBB...',
        '................'],
    'jingle_bell': [
        '................',
        '......oooo......',
        '.....oY..Yo.....',
        '......oYYo......',
        '....ooyyyyoo....',
        '...oyysyyyyYo...',
        '..oyysyyyyyyYo..',
        '..oysyyyyyyyYo..',
        '..oyyyyyyyyyYo..',
        '..oyoooooooyYo..',
        '..oyyyykkyyyYo..',
        '...oyyykkyyYo...',
        '....ooyyyYoo....',
        '......oooo......',
        '................',
        '................'],
    'nutcracker_toy': [
        '.....kkkkkk.....',
        '.....kkkkkk.....',
        '.....kyyyyk.....',
        '.....kkkkkk.....',
        '.....ffffff.....',
        '.....fkffkf.....',
        '.....fwwwwf.....',
        '....RrrrrrrR....',
        '...RryrrrryrR...',
        '...frrryyrrrf...',
        '...frrrrrrrrf...',
        '....RrrrrrrR....',
        '.....CCccCC.....',
        '.....CC..CC.....',
        '.....kk..kk.....',
        '.....kk..kk.....'],
    'star_shard': [
        '................',
        '.........o......',
        '........oyo.....',
        '.......oysyo....',
        '......oysyYo....',
        '.....oyssyYo....',
        '....oyssyyYo....',
        '....oysyyYo.....',
        '...oysyyyYo.....',
        '...oyyyyYo......',
        '..oyyyyYYo......',
        '..oyyYYYo.......',
        '...oYYoo........',
        '....oo..........',
        '................',
        '................'],
    'reindeer_antler': [
        '................',
        '..N.......N.....',
        '..Nn.....Nn.....',
        '...Nn...Nn...N..',
        '...Nn...Nn..Nn..',
        '....Nn.Nn..Nn...',
        '....NnNnn.Nn....',
        '.....Nnnnnn.....',
        '.N...Nnnnn......',
        '.Nn..Nnnn.......',
        '..NnnNnnn.......',
        '...NNnnnn.......',
        '.....Nnnn.......',
        '.....Nnnnn......',
        '......NNNN......',
        '................'],
    'snow_globe_toy': [
        '................',
        '.....CCCCCC.....',
        '...CCcccccccC...',
        '..CcciccccciccC.',
        '..Cccccgcccccc C',
        '.Cccicgggccicc C',
        '.Ccccgggggcccc C',
        '.Cccccgggccccc C',
        '.Cciigggggiicc C',
        '..CiiiinniiiiiC.',
        '..CiiiiiiiiiiiC.',
        '...CCiiiiiiCC...',
        '..NNNNNNNNNNNN..',
        '..NnnnnnnnnnnN..',
        '..NNNNNNNNNNNN..',
        '................'],
    'krampus_horn': [
        '................',
        '..........EE....',
        '.........EeeE...',
        '........EeeeE...',
        '.......EeeeE....',
        '......EeeeE.....',
        '.....EedeE......',
        '....EeeeE.......',
        '....EedeE.......',
        '...EeeeE........',
        '...EedeE........',
        '...EeeeE........',
        '..RrrrrrR.......',
        '..RrrrrrR.......',
        '...RRRRR........',
        '................'],
    'christmas_spirit': [
        '.......s........',
        '.......s........',
        '..s...sys...s...',
        '...s.syrys.s....',
        '....syrrrys.....',
        '...syrrgrrys....',
        '..syrrgggrrys...',
        'sssyrgggggryssss',
        '..syrrgggrrys...',
        '...syrrgrrys....',
        '....syrrrys.....',
        '...s.syrys.s....',
        '..s...sys...s...',
        '.......s........',
        '.......s........',
        '................'],
    'wrapping_paper': [
        '................',
        '................',
        '...........RR...',
        '.........RRrrR..',
        '.......RRrrwrR..',
        '.....RRrrwrrrR..',
        '...RRrrwrrrwrR..',
        '..RrrwrrrwrrRR..',
        '..RwrrrwrrRR....',
        '..RrrwrrRRWW....',
        '..RrrrRRWWwW....',
        '..RRRRWWwwwW....',
        '....WWwwwwWW....',
        '....WwwwWW......',
        '....WWWW........',
        '................'],
    'golden_wrapping_paper': [
        '................',
        '................',
        '...........oo...',
        '.........ooyyo..',
        '.......ooyysyo..',
        '.....ooyysyyyo..',
        '...ooyysyyysyo..',
        '..oyysyyysyyoo..',
        '..osyyysyyoo....',
        '..oyysyyooYY....',
        '..oyyyooYYyY....',
        '..ooooYYyyyY....',
        '....YYyyyyYY....',
        '....YyyyYY......',
        '....YYYY........',
        '................'],
    'present': [
        '................',
        '....yy....yy....',
        '...yYYy..yYYy...',
        '...yYYYyyYYYy...',
        '....yyYYYYyy....',
        '..RRRRRyyRRRRR..',
        '..RrrrryyrrrrR..',
        '..RRRRRyyRRRRR..',
        '...RrrryyrrrR...',
        '...RrrryyrrrR...',
        '...RrrryyrrrR...',
        '...RrrryyrrrR...',
        '...RrrryyrrrR...',
        '...RRRRyyRRRR...',
        '................',
        '................'],
    'mystery_present': [
        '................',
        '....gg....gg....',
        '...gGGg..gGGg...',
        '...gGGGggGGGg...',
        '....ggGGGGgg....',
        '..VVVVVggVVVVV..',
        '..VvvvvggvvvvV..',
        '..VVVVVggVVVVV..',
        '...VvviiivvvV...',
        '...VvivvvivvV...',
        '...VvvvviivvV...',
        '...VvvvivvvvV...',
        '...VvvvvvvvvV...',
        '...VVVViVVVVV...',
        '................',
        '................'],
    'krampus_bell': [
        '................',
        '......EEEE......',
        '.....Ee..eE.....',
        '......EeeE......',
        '....EEeeeeEE....',
        '...EeedeeeeeE...',
        '..EeedeeeeeeeE..',
        '..EedeeeeeeeeE..',
        '..EeerreerreeE..',
        '..EeerreerreeE..',
        '..EeeeeeeeeeeE..',
        '.EeeeeeRReeeeeE.',
        '.EEEEEERREEEEEE.',
        '......RrrR......',
        '.......RR.......',
        '................'],
}
for name, rows in ITEMS.items():
    rows = [r.replace(' ', '.') for r in rows]
    rows = [(r + '................')[:16] for r in rows]
    save(sprite(rows, P), ITEM_DIR, name)

# The mod picture shown in the mod list: the $1,000,000 drone seen from the front, drawn from the same
# block-by-block shape file as the giant drone in the hub (tools/make_drone.py writes that file).
ICON_COLOURS = ['#ffe45c', '#1f8a3c', '#ffffff', '#d8232a', '#fff6c2', '#ffffff', '#ffd23f', '#ff4a1e']   # gold hull, green panels, white neon...
bg = Image.new('RGBA', (128, 128), hexc('#7a1017'))
statue = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'millionxmas_statue.txt')
if os.path.exists(statue):
    with open(statue) as f:
        lines = f.read().split('\n')
    nx, ny, nz = [int(v) for v in lines[0].split()]
    cell = min(120 // nx, 120 // ny)
    ox, oy = (128 - nx * cell) // 2, (128 - ny * cell) // 2
    for gx in range(nx):
        for gy in range(ny):
            row = lines[1 + gx * ny + gy]
            front = next((c for c in row if c != '.'), None)      # the first block you meet looking from the front
            if front is not None:
                for dx in range(cell):
                    for dy in range(cell):
                        bg.putpixel((ox + gx * cell + dx, oy + (ny - 1 - gy) * cell + dy), hexc(ICON_COLOURS[int(front)]))
bg.save(os.path.join(ROOT, 'icon.png'))

# A contact sheet so a person can check every texture at a glance (not shipped in the mod).
names = sorted(os.listdir(BLOCK_DIR)) + sorted(os.listdir(ITEM_DIR))
cols = 12
sheet = Image.new('RGBA', (cols * 72, ((len(names) + cols - 1) // cols) * 72), (60, 60, 70, 255))
for i, n in enumerate(names):
    folder = BLOCK_DIR if i < len(os.listdir(BLOCK_DIR)) else ITEM_DIR
    t = Image.open(os.path.join(folder, n)).convert('RGBA').resize((64, 64), Image.NEAREST)
    sheet.alpha_composite(t, ((i % cols) * 72 + 4, (i // cols) * 72 + 4))
sheet.save('/tmp/mx_contact_sheet.png')
print('textures:', len(names))

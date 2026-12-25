#!/usr/bin/env python3
"""Turns a 3D mesh (.uemodel) into a blocky Minecraft model made of small boxes, plus one colour
texture per drone tier. All seven drones share the same shape; only the texture changes.

Step 1 (only when the mesh or the settings change):
    python3 tools/make_drone.py /path/to/AVI8_Drone.uemodel
  This saves the blocky shape in tools/drone_shape.json and a preview picture in /tmp/drone_preview.png.
  Needs: pip install numpy pillow zstandard
Step 2 happens by itself: tools/gen_data.py calls install() below, which copies the saved shape into the
  mod and writes one colour texture and one small model file per drone. To recolour a drone, change
  TIER_COLOURS and run gen_data.py. No mesh is needed for that.
"""
import json, os, sys
from PIL import Image

try:                      # only needed when converting a mesh, not when gen_data.py installs the saved shape
    import numpy as np
    import uemodel, meshview
except ImportError:
    np = None

# ---------------- settings you can change ----------------
VOXELS_WIDE = 32        # how many little cubes across the wingspan. More = finer shape but a heavier model.
                        # 24 = about 300 boxes (lightest), 32 = about 500, 40 = about 900 (finest).
UNITS_PER_VOXEL = 0.5   # size of one cube in Minecraft model units (16 units = 1 block)
SAMPLES = 3_000_000     # how many points are sprinkled on the mesh to find the cubes
# The mesh has six material slots, and this script adds two more for the thrusters.
# Each drone gives every slot one colour. The headlight and the thrusters look the same on every drone.
HEADLIGHT = '#ffffff'       # the lens in the middle of the front
THRUSTER_CORE = '#ffd23f'   # yellow middle of the thrusters at the back
THRUSTER_RIM = '#ff4a1e'    # red edge of the thrusters
#           hull plates, dark panels, neon lines, inner frame, pipes
TIER_COLOURS = [
    ('dollar_drone',                  ['#9a6a4a', '#4a4540', '#3fa9ff', '#6e5a48', '#8f8a80']),   # rusty junk, plain blue neon
    ('ten_dollar_drone',              ['#f4f1ea', '#d8232a', '#ff5fa2', '#b01a22', '#f7d9dc']),   # candy cane, pink neon
    ('hundred_dollar_drone',          ['#bfeaff', '#2a6f9e', '#7dfcff', '#5aa0cc', '#f0fbff']),   # frost, ice neon
    ('thousand_dollar_drone',         ['#a9682f', '#6b3d17', '#7dff9a', '#fbf7f2', '#ffd23f']),   # gingerbread, mint neon
    ('ten_thousand_dollar_drone',     ['#ffd94a', '#a51a20', '#fff27a', '#e0a51e', '#fff1a8']),   # jingle bell gold, yellow neon
    ('hundred_thousand_dollar_drone', ['#232f78', '#0e1433', '#ffe45c', '#3a4fb0', '#c9d4ff']),   # north star, gold neon
    ('million_dollar_drone',          ['#ffe45c', '#1f8a3c', '#ffffff', '#d8232a', '#fff6c2']),   # christmas gold, white neon
]
NEON_SLOT = 2           # the neon lines
LENS_SLOT = 5           # the headlight
THRUSTER_CORE_SLOT = 6
THRUSTER_RIM_SLOT = 7
GLOWING_SLOTS = (NEON_SLOT, LENS_SLOT, THRUSTER_CORE_SLOT, THRUSTER_RIM_SLOT)   # these shine in the dark
THRUSTER_DEPTH = 6      # only the rear-most cubes this deep can be thrusters
SMALL_SLOT_BOOST = {2: 4.0, 5: 6.0}   # neon and lens are tiny, so they win ties and do not vanish
STATUE_WIDE = 27        # the giant drone in the hub is this many BLOCKS from wing tip to wing tip
# ---------------------------------------------------------

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'millionxmas')


def all_colours(tier_colours):
    """The eight colours of one drone, in slot order."""
    return list(tier_colours) + [HEADLIGHT, THRUSTER_CORE, THRUSTER_RIM]


def hexc(h):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


def voxelize(lod):
    """Returns a 3D grid of material slots (-1 = empty), in Minecraft axes: x right, y up, z back."""
    pts, _, mat = meshview.sample_surface(lod, SAMPLES)
    # The mesh has X = wingspan, Y = forward (the lens end), Z = up.  Minecraft wants y up and north (-z) as front.
    mc = np.stack([pts[:, 0], pts[:, 2], -pts[:, 1]], axis=1)
    lo, hi = mc.min(0), mc.max(0)
    size = (hi[0] - lo[0]) / VOXELS_WIDE
    dims = np.ceil((hi - lo) / size - 1e-6).astype(int)
    idx = np.minimum(((mc - lo) / size).astype(int), dims - 1)
    slots = len(lod['materials'])
    votes = np.zeros((dims[0], dims[1], dims[2], slots))
    weight = np.array([SMALL_SLOT_BOOST.get(k, 1.0) for k in range(slots)])
    np.add.at(votes, (idx[:, 0], idx[:, 1], idx[:, 2], mat), weight[mat])
    total = votes.sum(3)
    grid = np.where(total > 0, votes.argmax(3), -1)
    # Drop cubes hit by only a few stray points; they are specks of noise.
    grid[total < max(3.0, SAMPLES / 1_000_000 * 1.5)] = -1
    return add_thrusters(tidy(grid))


def shifted(a, dx, dy, dz, fill):
    """The same grid moved by one cell, so a[x] can be compared with its neighbour."""
    p = np.pad(a, 1, constant_values=fill)
    return p[1 + dx:1 + dx + a.shape[0], 1 + dy:1 + dy + a.shape[1], 1 + dz:1 + dz + a.shape[2]]


def tidy(grid):
    """Two clean-ups that make the drone look better AND lighter:
    1. fill pin-holes (an empty cell with filled cells on at least five of its six sides);
    2. on the big surfaces, repaint lone odd-coloured cubes to match the cubes around them."""
    big = (0, 1, 3)                                   # hull plates, dark panels, inner frame
    six = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]
    around = [(a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1)]
    filled_sides = sum((shifted(grid, *d, -1) >= 0).astype(int) for d in six)
    holes = (grid < 0) & (filled_sides >= 5)
    counts = np.stack([sum((shifted(grid, *d, -1) == k).astype(int) for d in around) for k in range(6)], axis=3)
    out = grid.copy()
    out[holes] = counts.argmax(3)[holes]
    counts = np.stack([sum((shifted(out, *d, -1) == k).astype(float) for d in around) for k in big], axis=3)
    best = np.array(big)[counts.argmax(3)]
    own = np.zeros(out.shape)
    for i, k in enumerate(big):
        own[out == k] = counts[..., i][out == k]
    repaint = np.isin(out, big) & (counts.max(3) > own * 1.5)
    out[repaint] = best[repaint]
    return out


def add_thrusters(grid):
    """Paints the dark vents at the back of the drone as thrusters: yellow in the middle, red at the edge.
    A cube counts as a vent when it is a dark panel near the back with nothing behind it."""
    nz = grid.shape[2]
    depth = np.arange(nz)[None, None, :] >= nz - THRUSTER_DEPTH
    open_behind = shifted(grid, 0, 0, 1, -1) < 0
    low = np.arange(grid.shape[1])[None, :, None] < grid.shape[1] * 0.6      # not the fin tips at the top
    vent = (grid == 1) & depth & open_behind & low
    core = vent & shifted(vent, 1, 0, 0, False) & shifted(vent, -1, 0, 0, False)
    out = grid.copy()
    out[vent] = THRUSTER_RIM_SLOT
    out[core] = THRUSTER_CORE_SLOT
    return out


def neighbours_filled(grid):
    """For every cell: are all six neighbours filled? (Such a cube can never be seen.)"""
    f = np.pad(grid >= 0, 1, constant_values=False)
    return (f[:-2, 1:-1, 1:-1] & f[2:, 1:-1, 1:-1] & f[1:-1, :-2, 1:-1] & f[1:-1, 2:, 1:-1] & f[1:-1, 1:-1, :-2] & f[1:-1, 1:-1, 2:])


def merge_boxes(grid):
    """Joins neighbouring cubes of the same slot into bigger boxes. Returns (x0, y0, z0, x1, y1, z1, slot)."""
    hidden = neighbours_filled(grid) & (grid >= 0)
    done = np.zeros(grid.shape, bool)
    boxes = []
    nx, ny, nz = grid.shape

    def ok(region_grid, region_done, region_hidden, slot):
        # a cell may join if it is the same slot and not used yet, or if it is hidden (hidden cells can be shared)
        return bool(np.all(((region_grid == slot) & ~region_done) | region_hidden))

    for x in range(nx):
        for y in range(ny):
            for z in range(nz):
                slot = grid[x, y, z]
                if slot < 0 or done[x, y, z] or hidden[x, y, z]:
                    continue
                x1, y1, z1 = x + 1, y + 1, z + 1
                while z1 < nz and ok(grid[x:x1, y:y1, z1:z1 + 1], done[x:x1, y:y1, z1:z1 + 1], hidden[x:x1, y:y1, z1:z1 + 1], slot):
                    z1 += 1
                while y1 < ny and ok(grid[x:x1, y1:y1 + 1, z:z1], done[x:x1, y1:y1 + 1, z:z1], hidden[x:x1, y1:y1 + 1, z:z1], slot):
                    y1 += 1
                while x1 < nx and ok(grid[x1:x1 + 1, y:y1, z:z1], done[x1:x1 + 1, y:y1, z:z1], hidden[x1:x1 + 1, y:y1, z:z1], slot):
                    x1 += 1
                done[x:x1, y:y1, z:z1] = True
                boxes.append((x, y, z, x1, y1, z1, int(slot)))
    return boxes


def face_visible(grid, box, face):
    """A box side is skipped when every cube next to it is filled, because nobody can ever see it."""
    x0, y0, z0, x1, y1, z1, _ = box
    filled = grid >= 0
    nx, ny, nz = grid.shape
    if face == 'west':
        return x0 == 0 or not filled[x0 - 1, y0:y1, z0:z1].all()
    if face == 'east':
        return x1 == nx or not filled[x1, y0:y1, z0:z1].all()
    if face == 'down':
        return y0 == 0 or not filled[x0:x1, y0 - 1, z0:z1].all()
    if face == 'up':
        return y1 == ny or not filled[x0:x1, y1, z0:z1].all()
    if face == 'north':
        return z0 == 0 or not filled[x0:x1, y0:y1, z0 - 1].all()
    return z1 == nz or not filled[x0:x1, y0:y1, z1].all()


def build_model(grid, boxes):
    dims = np.array(grid.shape)
    offset = 8.0 - dims * UNITS_PER_VOXEL / 2.0     # centres the drone on the middle of the block
    elements = []
    faces_total = 0
    for box in boxes:
        x0, y0, z0, x1, y1, z1, slot = box
        u = slot * 2 + 0.5                            # each slot owns a 2 by 2 pixel square in the texture
        faces = {}
        for face in ('north', 'south', 'east', 'west', 'up', 'down'):
            if face_visible(grid, box, face):
                faces[face] = {'uv': [u, 0.5, u + 1.0, 1.5], 'texture': '#p'}
        if not faces:
            continue
        faces_total += len(faces)
        el = {'from': [round(float(offset[0] + x0 * UNITS_PER_VOXEL), 3), round(float(offset[1] + y0 * UNITS_PER_VOXEL), 3), round(float(offset[2] + z0 * UNITS_PER_VOXEL), 3)],
              'to': [round(float(offset[0] + x1 * UNITS_PER_VOXEL), 3), round(float(offset[1] + y1 * UNITS_PER_VOXEL), 3), round(float(offset[2] + z1 * UNITS_PER_VOXEL), 3)],
              'faces': faces}
        if slot in GLOWING_SLOTS:
            el['light_emission'] = 15
        elements.append(el)
    model = {
        'gui_light': 'side',
        'textures': {'p': 'millionxmas:item/drone_palette_1', 'particle': 'millionxmas:item/drone_palette_1'},
        'elements': elements,
        'display': {
            'gui': {'rotation': [25, 215, 0], 'translation': [0, 0, 0], 'scale': [0.98, 0.98, 0.98]},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.4, 0.4, 0.4]},
            'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.8, 0.8, 0.8]},
            'thirdperson_righthand': {'rotation': [20, 0, 0], 'translation': [0, 3, 1], 'scale': [0.4, 0.4, 0.4]},
            'thirdperson_lefthand': {'rotation': [20, 0, 0], 'translation': [0, 3, 1], 'scale': [0.4, 0.4, 0.4]},
            'firstperson_righthand': {'rotation': [5, 190, 0], 'translation': [0, 2, 0], 'scale': [0.45, 0.45, 0.45]},
            'firstperson_lefthand': {'rotation': [5, 170, 0], 'translation': [0, 2, 0], 'scale': [0.45, 0.45, 0.45]},
        },
    }
    return model, faces_total


def write_json(path, obj, compact=False):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        if compact:
            json.dump(obj, f, separators=(',', ':'))
        else:
            json.dump(obj, f, indent=2)
        f.write('\n')


def preview(grid, out_path):
    """A picture of all seven drones, drawn from the cubes, to check the result without starting the game."""
    cells = np.argwhere(grid >= 0)
    slots = grid[grid >= 0]
    rng = np.random.default_rng(3)
    reps = 400
    pts = (cells[:, None, :] + rng.random((len(cells), reps, 3))).reshape(-1, 3)
    # snap each point to the nearest side of its cube so the cubes look solid and get side shading
    frac = pts - np.floor(pts)
    axis = rng.integers(0, 3, len(pts))
    side = rng.integers(0, 2, len(pts))
    frac[np.arange(len(pts)), axis] = side
    pts = np.floor(pts) + frac
    shade_table = np.array([[0.62, 0.62], [0.5, 1.0], [0.8, 0.8]])    # x sides, y bottom/top, z sides
    shade = shade_table[axis, side]
    slot_rep = np.repeat(slots, reps)
    tiles = []
    for right0 in ((-0.80, 0.0, -0.60), (0.80, 0.0, 0.60)):       # first row: from the front, second row: from behind
        right = np.array(right0)
        up = np.array([0.0, 1.0, 0.0])
        toward = np.cross(right, up)
        up = up * 0.9 + toward * 0.42
        up -= right * (up @ right)
        up /= np.linalg.norm(up)
        for name, colours in TIER_COLOURS:
            base = np.array([hexc(c) for c in all_colours(colours)], dtype=float)
            col = base[slot_rep] * shade[:, None]
            glowing = np.isin(slot_rep, GLOWING_SLOTS)
            col[glowing] = base[slot_rep][glowing]
            tiles.append(meshview.splat(pts, np.clip(col, 0, 255).astype(np.uint8), right, up, size=300))
    sheet = Image.new('RGB', (300 * 7, 300 * 2), (26, 26, 26))
    for i, t in enumerate(tiles):
        sheet.paste(t, ((i % 7) * 300, (i // 7) * 300))
    sheet.save(out_path)


SHAPE_FILE = os.path.join(HERE, 'drone_shape.json')
STATUE_FILE = os.path.join(HERE, '..', 'src', 'main', 'resources', 'millionxmas_statue.txt')


def export_statue(lod):
    """Saves a small copy of the drone, one cube per block, for the giant drone statue in the hub.
    File layout: first line = sizes "x y z". Then one line per (x, y) column, holding one letter per z:
    '.' = empty, a digit = the colour slot (0 hull, 1 dark panels, 2 neon, 3 frame, 4 pipes, 5 lens, 6 and 7 thrusters)."""
    global VOXELS_WIDE
    keep = VOXELS_WIDE
    VOXELS_WIDE = STATUE_WIDE
    try:
        grid = voxelize(lod)
    finally:
        VOXELS_WIDE = keep
    nx, ny, nz = grid.shape
    with open(STATUE_FILE, 'w') as f:
        f.write('%d %d %d\n' % (nx, ny, nz))
        for x in range(nx):
            for y in range(ny):
                f.write(''.join('.' if grid[x, y, z] < 0 else str(int(grid[x, y, z])) for z in range(nz)) + '\n')
    print('statue', grid.shape, 'blocks', int((grid >= 0).sum()))


def install(assets=ASSETS):
    """Writes the drone into the mod: the shared shape, then a texture, a model and an item file per drone."""
    with open(SHAPE_FILE) as f:
        model = json.load(f)
    write_json(os.path.join(assets, 'models', 'item', 'drone_base.json'), model, compact=True)
    os.makedirs(os.path.join(assets, 'textures', 'item'), exist_ok=True)
    for tier, (name, colours) in enumerate(TIER_COLOURS, start=1):
        tex = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
        for slot, c in enumerate(all_colours(colours)):
            for dx in range(2):
                for dy in range(2):
                    tex.putpixel((slot * 2 + dx, dy), hexc(c) + (255,))
        tex.save(os.path.join(assets, 'textures', 'item', f'drone_palette_{tier}.png'))
        tex_name = f'millionxmas:item/drone_palette_{tier}'
        write_json(os.path.join(assets, 'models', 'item', name + '.json'), {'parent': 'millionxmas:item/drone_base', 'textures': {'p': tex_name, 'particle': tex_name}})
        write_json(os.path.join(assets, 'items', name + '.json'), {'model': {'type': 'minecraft:model', 'model': 'millionxmas:item/' + name}})


def main():
    src = sys.argv[1]
    mesh = uemodel.load(src)
    lod = mesh['lods'][0]
    grid = voxelize(lod)
    boxes = merge_boxes(grid)
    model, faces_total = build_model(grid, boxes)
    print('grid', grid.shape, 'cubes', int((grid >= 0).sum()), 'boxes', len(model['elements']), 'sides drawn', faces_total, '=', faces_total * 2, 'triangles')
    names = [m['name'] for m in lod['materials']] + ['thruster core', 'thruster rim']
    for k, name in enumerate(names):
        print('  slot', k, name, 'cubes', int((grid == k).sum()))
    write_json(SHAPE_FILE, model, compact=True)
    install()
    export_statue(lod)
    preview(grid, '/tmp/drone_preview.png')
    print('shape file: %d KB' % (os.path.getsize(SHAPE_FILE) // 1024))


if __name__ == '__main__':
    main()

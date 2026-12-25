#!/usr/bin/env python3
"""Turns the walker mech mesh (.obj) into the blocky Krampus boss model, painted to look evil.

Step 1 (only when the mesh or the settings change):
    python3 tools/make_boss.py /path/to/Drone_Armor_Assembled.obj
  This saves the blocky shape in tools/boss_shape.json and a preview picture in /tmp/boss_preview.png.
  Needs: pip install numpy pillow
Step 2 happens by itself: tools/gen_data.py calls install() below, which copies the saved shape into the
  mod and writes the colour texture. To recolour the boss, change COLOURS and run gen_data.py.

The mesh file has no colours in it, so this script chooses them:
  black armour everywhere, blood red on the parts that stick out, glowing red in the deep grooves,
  glowing eyes, a glowing chest core, and a pair of Krampus horns that are not in the mesh at all.
The spokes inside the two shoulder rings are cut out; the mod puts spinning blades there instead.
"""
import json, os, sys
from PIL import Image

try:
    import numpy as np
    import objmesh, meshview
    from make_drone import merge_boxes, face_visible, shifted
except ImportError:
    np = None

# ---------------- settings you can change ----------------
VOXELS_TALL = 44          # how many little cubes from feet to the top of the rotors
UNITS_PER_VOXEL = 1.0     # size of one cube in model units (16 units = 1 block). The model may not be taller than 48.
SAMPLES = 3_000_000
#            slot: colour
COLOURS = [
    '#25232b',   # 0 black armour
    '#8f151c',   # 1 blood red plates (the parts that stick out)
    '#45424e',   # 2 gunmetal (rotor rings, joints)
    '#ff2a12',   # 3 glowing red (grooves, eyes)
    '#ffb020',   # 4 glowing orange (chest core, rotor hubs)
    '#e6dcc2',   # 5 horn bone
    '#0c0c10',   # 6 visor (the dark face under the hood)
    '#b3121a',   # 7 bright red trim (horn tips, hood edge)
]
GLOWING_SLOTS = (3, 4)
PLATE_EXPOSURE = 0.62     # cubes with more open space around them than this become red plates
GROOVE_EXPOSURE = 0.36    # cubes with less open space than this become glowing grooves
# The left shoulder rotor, in cube numbers (the right one is its mirror image).
ROTOR_CENTRE = (5.5, 38.0)   # x, y of the middle of the ring
ROTOR_HOLE = 4.4             # everything closer to the middle than this is cut out (the old spokes)
ROTOR_MIN_Z = 9              # only cut cubes at least this far back (keeps the shoulder armour in front)
ROTOR_Z = 12.5               # where the spinning blades sit (front to back)
HORN_ROWS = 4                # extra rows added above the model for the horns
# ---------------------------------------------------------

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'millionxmas')
SHAPE_FILE = os.path.join(HERE, 'boss_shape.json')


def hexc(h):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16))


def voxelize(lod):
    """Returns a grid of colour slots (-1 = empty) in Minecraft axes: x right, y up, front = north (-z)."""
    pts, _, _ = meshview.sample_surface(lod, SAMPLES)
    # The mesh has Y up and its front at +Z. Turning it half way round puts the front at -z without mirroring it.
    mc = np.stack([-pts[:, 0], pts[:, 1], -pts[:, 2]], axis=1)
    lo, hi = mc.min(0), mc.max(0)
    size = (hi[1] - lo[1]) / VOXELS_TALL
    dims = np.ceil((hi - lo) / size - 1e-6).astype(int)
    idx = np.minimum(((mc - lo) / size).astype(int), dims - 1)
    count = np.zeros(dims)
    np.add.at(count, (idx[:, 0], idx[:, 1], idx[:, 2]), 1)
    filled = count >= 6
    # make it exactly symmetric left to right (the mesh almost is; this removes the lopsided specks)
    if filled[-1].sum() < filled[0].sum() * 0.3:
        filled = filled[:-1]
    filled = filled | filled[::-1]
    filled = cut_rotor_spokes(filled)
    filled = fill_pinholes(filled)
    grid = paint(filled)
    return add_horns(grid)


def cut_rotor_spokes(filled):
    nx, ny, nz = filled.shape
    x = np.arange(nx)[:, None, None] + 0.5
    y = np.arange(ny)[None, :, None] + 0.5
    z = np.arange(nz)[None, None, :]
    out = filled.copy()
    for cx in (ROTOR_CENTRE[0], nx - ROTOR_CENTRE[0]):
        inside = (np.hypot(x - cx, y - ROTOR_CENTRE[1]) < ROTOR_HOLE) & (z >= ROTOR_MIN_Z)
        out &= ~inside
    return out


def fill_pinholes(filled):
    grid = np.where(filled, 0, -1)
    six = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]
    sides = sum((shifted(grid, *d, -1) >= 0).astype(int) for d in six)
    return filled | ((grid < 0) & (sides >= 5))


def exposure(filled, reach=2):
    """For every cube: how much of the space around it is empty (0 = buried, 1 = sticking out alone)."""
    n = 2 * reach + 1
    pad = np.pad(filled.astype(float), reach, constant_values=0.0)
    total = np.zeros(filled.shape)
    for dx in range(n):
        for dy in range(n):
            for dz in range(n):
                total += pad[dx:dx + filled.shape[0], dy:dy + filled.shape[1], dz:dz + filled.shape[2]]
    return 1.0 - total / n ** 3


def paint(filled):
    nx, ny, nz = filled.shape
    grid = np.where(filled, 0, -1)
    e = exposure(filled)
    x = np.arange(nx)[:, None, None] + 0.5
    y = np.arange(ny)[None, :, None] + 0.5
    z = np.arange(nz)[None, None, :] + 0.5
    mid = nx / 2.0
    # is the cube visible from outside at all? (grooves only matter on the surface)
    six = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]
    open_sides = sum((shifted(grid, *d, -1) < 0).astype(int) for d in six)
    surface = filled & (open_sides > 0)

    grid[filled & (e > PLATE_EXPOSURE)] = 1
    grid[surface & (e < GROOVE_EXPOSURE) & (open_sides <= 2)] = 3

    # the two rotor rings: gunmetal, with a glowing rim at the front
    for cx in (ROTOR_CENTRE[0], nx - ROTOR_CENTRE[0]):
        d = np.hypot(x - cx, y - ROTOR_CENTRE[1])
        ring = filled & (d >= ROTOR_HOLE) & (d < ROTOR_HOLE + 2.6) & (z >= ROTOR_MIN_Z - 1) & (y > ROTOR_CENTRE[1] - 7)
        grid[ring] = 2
        front_rim = ring & (shifted(grid, 0, 0, -1, -1) < 0) & (d < ROTOR_HOLE + 1.2)
        grid[front_rim] = 3

    # the head: dark visor in the lower front, two glowing eyes, a red edge on the hood
    head = filled & (np.abs(x - mid) < 4.2) & (y >= 33) & (y < 41)
    front_most = head & (shifted(grid, 0, 0, -1, -1) < 0)
    grid[head & (grid == 3)] = 0
    grid[head & (grid == 1)] = 0
    grid[front_most & (y < 36.5)] = 6
    grid[front_most & (y >= 36.5) & (y < 37.5)] = 7
    eyes = front_most & (y > 34) & (y < 35) & (np.abs(np.abs(x - mid) - 1.5) < 0.6)
    grid[eyes] = 3

    # the chest core: a small glowing diamond in the middle of the chest
    chest_front = filled & (shifted(grid, 0, 0, -1, -1) < 0) & (y > 24) & (y < 30)
    core = chest_front & ((np.abs(x - mid) + np.abs(y - 27.0)) < 2.2)
    grid[core] = 4
    return grid


def add_horns(grid):
    """Two Krampus horns on top of the hood. They rise, lean outwards a little and curl back in at the tip."""
    nx, ny, nz = grid.shape
    out = np.full((nx, ny + HORN_ROWS, nz), -1)
    out[:, :ny, :] = grid
    mid = nx // 2
    # (steps up from the top of the hood, sideways from the middle, how far back, thick?, colour slot)
    path = [(0, 3, 3, True, 5), (1, 3, 3, True, 5), (2, 4, 4, True, 5), (3, 4, 4, False, 5), (4, 5, 5, False, 5),
            (5, 5, 5, False, 5), (6, 5, 6, False, 7), (7, 4, 6, False, 7)]
    base_y = 39
    for up, side, back, thick, slot in path:
        for sign in (-1, 1):
            xx = mid + sign * side - (1 if sign < 0 else 0)
            yy = base_y + up
            if yy >= out.shape[1]:
                continue
            for dx in ((0, -sign) if thick else (0,)):
                for dz in ((0, 1) if thick else (0,)):
                    if out[xx + dx, yy, back + dz] < 0:
                        out[xx + dx, yy, back + dz] = slot
    return out


def build_model(grid, boxes):
    dims = np.array(grid.shape)
    # centred left-right and front-back; the feet sit as low as the model format allows (-16)
    offset = np.array([8.0 - dims[0] * UNITS_PER_VOXEL / 2.0, -16.0, 8.0 - dims[2] * UNITS_PER_VOXEL / 2.0])
    elements = []
    faces_total = 0
    for box in boxes:
        x0, y0, z0, x1, y1, z1, slot = box
        u = slot * 2 + 0.5
        faces = {}
        for face in ('north', 'south', 'east', 'west', 'up', 'down'):
            if face_visible(grid, box, face):
                faces[face] = {'uv': [u, 0.5, u + 1.0, 1.5], 'texture': '#p'}
        if not faces:
            continue
        faces_total += len(faces)
        el = {'from': [round(float(offset[i] + v * UNITS_PER_VOXEL), 3) for i, v in enumerate((x0, y0, z0))],
              'to': [round(float(offset[i] + v * UNITS_PER_VOXEL), 3) for i, v in enumerate((x1, y1, z1))],
              'faces': faces}
        if slot in GLOWING_SLOTS:
            el['light_emission'] = 15
        elements.append(el)
    tex = 'millionxmas:item/krampus_palette'
    model = {
        'gui_light': 'side',
        'textures': {'p': tex, 'particle': tex},
        'elements': elements,
        'display': {
            'gui': {'rotation': [20, 200, 0], 'translation': [0, -1.5, 0], 'scale': [0.3, 0.3, 0.3]},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 6, 0], 'scale': [0.3, 0.3, 0.3]},
            'fixed': {'rotation': [0, 180, 0], 'translation': [0, -1.5, 0], 'scale': [0.32, 0.32, 0.32]},
            'thirdperson_righthand': {'rotation': [0, 0, 0], 'translation': [0, 6, 0], 'scale': [0.25, 0.25, 0.25]},
            'firstperson_righthand': {'rotation': [0, 190, 0], 'translation': [0, 6, 0], 'scale': [0.25, 0.25, 0.25]},
        },
    }
    # Numbers the mod needs to place the spinning blades, written into the shape file next to the model.
    info = {
        'cubes_tall': int(dims[1]), 'cubes_wide': int(dims[0]),
        'feet_y_units': -16.0,
        'rotor_x_units': float((dims[0] / 2.0 - ROTOR_CENTRE[0]) * UNITS_PER_VOXEL),
        'rotor_y_units': float(ROTOR_CENTRE[1] * UNITS_PER_VOXEL),
        'rotor_z_units': float((ROTOR_Z - dims[2] / 2.0) * UNITS_PER_VOXEL),
        'rotor_radius_units': float(ROTOR_HOLE * UNITS_PER_VOXEL),
    }
    return model, faces_total, info


def rotor_model():
    """The spinning part: a hub and two blades, centred on the middle of the model so it turns on the spot."""
    r = ROTOR_HOLE * UNITS_PER_VOXEL - 0.3
    def box(x0, y0, z0, x1, y1, z1, slot, glow=False):
        u = slot * 2 + 0.5
        el = {'from': [8 + x0, 8 + y0, 8 + z0], 'to': [8 + x1, 8 + y1, 8 + z1],
              'faces': {f: {'uv': [u, 0.5, u + 1.0, 1.5], 'texture': '#p'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
        if glow:
            el['light_emission'] = 15
        return el
    tex = 'millionxmas:item/krampus_palette'
    return {'textures': {'p': tex, 'particle': tex},
            'elements': [box(-r, -0.6, -0.3, r, 0.6, 0.3, 2),            # one long blade (two arms)
                         box(-0.6, -r, -0.3, 0.6, r, 0.3, 2),            # the crossing blade
                         box(-r, -0.6, -0.35, -r + 1.0, 0.6, 0.35, 7),   # red blade tips
                         box(r - 1.0, -0.6, -0.35, r, 0.6, 0.35, 7),
                         box(-0.6, -r, -0.35, 0.6, -r + 1.0, 0.35, 7),
                         box(-0.6, r - 1.0, -0.35, 0.6, r, 0.35, 7),
                         box(-1.0, -1.0, -0.8, 1.0, 1.0, 0.8, 4, True)]}  # glowing hub


def write_json(path, obj, compact=False):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, separators=(',', ':')) if compact else json.dump(obj, f, indent=2)
        f.write('\n')


def preview(grid, out_path):
    cells = np.argwhere(grid >= 0)
    slots = grid[grid >= 0]
    rng = np.random.default_rng(3)
    reps = 260
    pts = (cells[:, None, :] + rng.random((len(cells), reps, 3))).reshape(-1, 3)
    frac = pts - np.floor(pts)
    axis = rng.integers(0, 3, len(pts))
    side = rng.integers(0, 2, len(pts))
    frac[np.arange(len(pts)), axis] = side
    pts = np.floor(pts) + frac
    shade = np.array([[0.62, 0.62], [0.5, 1.0], [0.8, 0.8]])[axis, side]
    slot_rep = np.repeat(slots, reps)
    base = np.array([hexc(c) for c in COLOURS], dtype=float)
    col = base[slot_rep] * shade[:, None]
    glowing = np.isin(slot_rep, GLOWING_SLOTS)
    col[glowing] = base[slot_rep][glowing]
    col = np.clip(col * 1.0 + 6, 0, 255).astype(np.uint8)
    tiles = []
    for right0 in ((-1.0, 0.0, 0.0), (-0.8, 0.0, -0.6), (0.0, 0.0, -1.0), (0.8, 0.0, 0.6)):   # front, front corner, side, back corner
        right = np.array(right0)
        up = np.array([0.0, 1.0, 0.0])
        tiles.append(meshview.splat(pts, col, right, up, size=440))
    sheet = Image.new('RGB', (440 * 4, 440), (26, 26, 26))
    for i, t in enumerate(tiles):
        sheet.paste(t, (i * 440, 0))
    sheet.save(out_path)


def install(assets=ASSETS):
    """Writes the boss into the mod: the shape, the spinning blades, the colour texture and the item files."""
    with open(SHAPE_FILE) as f:
        saved = json.load(f)
    write_json(os.path.join(assets, 'models', 'item', 'krampus_mech.json'), saved['model'], compact=True)
    write_json(os.path.join(assets, 'models', 'item', 'krampus_rotor.json'), saved['rotor'])
    os.makedirs(os.path.join(assets, 'textures', 'item'), exist_ok=True)
    tex = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    for slot, c in enumerate(COLOURS):
        for dx in range(2):
            for dy in range(2):
                tex.putpixel((slot * 2 + dx, dy), hexc(c) + (255,))
    tex.save(os.path.join(assets, 'textures', 'item', 'krampus_palette.png'))
    for name in ('krampus_mech', 'krampus_rotor'):
        write_json(os.path.join(assets, 'items', name + '.json'), {'model': {'type': 'minecraft:model', 'model': 'millionxmas:item/' + name}})
    return saved['info']


def main():
    lod = objmesh.load_obj(sys.argv[1])
    grid = voxelize(lod)
    boxes = merge_boxes(grid)
    model, faces_total, info = build_model(grid, boxes)
    print('grid', grid.shape, 'cubes', int((grid >= 0).sum()), 'boxes', len(model['elements']), 'sides drawn', faces_total, '=', faces_total * 2, 'triangles')
    for k in range(len(COLOURS)):
        print('  slot', k, COLOURS[k], 'cubes', int((grid == k).sum()))
    print('info', info)
    write_json(SHAPE_FILE, {'model': model, 'rotor': rotor_model(), 'info': info}, compact=True)
    install()
    preview(grid, '/tmp/boss_preview.png')
    print('shape file: %d KB' % (os.path.getsize(SHAPE_FILE) // 1024))


if __name__ == '__main__':
    main()

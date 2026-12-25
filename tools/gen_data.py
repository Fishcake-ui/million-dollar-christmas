#!/usr/bin/env python3
"""Writes every data file of the mod: models, names, recipes, loot tables, tags and world generation.
Run:  python3 tools/gen_data.py /path/to/unpacked/minecraft/data
The one argument is a folder holding the vanilla "data/minecraft" files. A few world generation files are
copied from vanilla and then changed, so they always match the game version."""
import json, os, sys, copy, shutil

NS = 'millionxmas'
HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
ASSETS = os.path.join(RES, 'assets', NS)
DATA = os.path.join(RES, 'data', NS)
MCDATA = os.path.join(RES, 'data', 'minecraft')
VANILLA = sys.argv[1] if len(sys.argv) > 1 else '/path/to/data/minecraft'

# start clean, but keep the textures
for folder in (os.path.join(RES, 'data'), os.path.join(ASSETS, 'models'), os.path.join(ASSETS, 'blockstates'), os.path.join(ASSETS, 'items'), os.path.join(ASSETS, 'lang')):  # the sounds folder (the songs) is kept too
    shutil.rmtree(folder, ignore_errors=True)


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def vanilla(rel):
    with open(os.path.join(VANILLA, rel)) as f:
        return json.load(f)


def m(name):
    return f'{NS}:{name}'


# ====================================================================================
# NAMES
# ====================================================================================
SIMPLE_BLOCKS = {
    'candy_cane_block': 'Candy Cane Block', 'peppermint_ore': 'Peppermint Ore', 'holly_leaves': 'Holly Bush',
    'gingerbread_block': 'Gingerbread Block', 'frosting_block': 'Frosting Block', 'chocolate_block': 'Chocolate Block',
    'gumdrop_ore': 'Gumdrop Ore', 'gumdrop_block_red': 'Red Gumdrop Block', 'gumdrop_block_green': 'Green Gumdrop Block',
    'coal_stone': 'Coal Stone', 'star_ore': 'Star Ore',
    'north_pole_globe': 'North Pole Globe', 'candy_globe': 'Candy Kingdom Globe', 'coal_globe': 'Coal Realm Globe', 'home_globe': 'Home Globe',
}
MACHINES = {'candy_crusher': 'Candy Crusher', 'gift_wrapper': 'Gift Wrapper', 'santas_mailbox': "Santa's Mailbox", 'elf_bank': 'Elf Bank'}
MONEY = {'dollar_1': '$1 Coin', 'dollar_10': '$10 Bill', 'dollar_100': '$100 Bill', 'dollar_1000': '$1,000 Bill',
         'dollar_10000': '$10,000 Bill', 'dollar_100000': '$100,000 Bill', 'dollar_1000000': '$1,000,000 Bill'}
ITEMS = {
    'candy_cane': 'Candy Cane', 'peppermint': 'Peppermint', 'holly_berries': 'Holly Berries', 'wooden_toy': 'Wooden Toy Train',
    'gumdrop': 'Gumdrop', 'gingerbread_man': 'Gingerbread Man', 'jingle_bell': 'Jingle Bell', 'nutcracker_toy': 'Nutcracker Toy',
    'star_shard': 'Star Shard', 'reindeer_antler': 'Reindeer Antler', 'snow_globe_toy': 'Snow Globe Toy', 'krampus_horn': 'RX 8 Horn',
    'christmas_spirit': 'Christmas Spirit', 'wrapping_paper': 'Wrapping Paper', 'golden_wrapping_paper': 'Golden Wrapping Paper',
    'present': 'Present', 'mystery_present': 'Mystery Present', 'krampus_bell': 'RX 8 Bell',
}

# In the game a drone is called an AVEM. The file names keep the word "drone".
DRONES = {'dollar_drone': '$1 AVEM', 'ten_dollar_drone': '$10 Candy Cane AVEM', 'hundred_dollar_drone': '$100 Frostbite AVEM',
          'thousand_dollar_drone': '$1,000 Gingerbread AVEM', 'ten_thousand_dollar_drone': '$10,000 Jingle Bell AVEM',
          'hundred_thousand_dollar_drone': '$100,000 North Star AVEM', 'million_dollar_drone': '$1,000,000 Christmas AVEM'}
# Items that exist but have no flat picture of their own: the troll drone and the two pieces of the boss model.
OTHER_NAMES = {'knockoff_million_dollar_drone': '$1,000,000 AVEM (Totally Real)', 'krampus_mech': 'RX 8', 'krampus_rotor': 'RX 8 Rotor'}
WORKBENCH = 'santas_workbench'

lang = {'itemGroup.millionxmas': 'Million Dollar Christmas', f'tag.item.{NS}.money': 'Money', f'generator.{NS}.snow_globe': 'Christmas Snow Globe',
        f'generator.{NS}.snow_globe.info': 'A snow globe hub with three Christmas dimensions.'}
for k, v in {**SIMPLE_BLOCKS, **MACHINES}.items():
    lang[f'block.{NS}.{k}'] = v
lang[f'block.{NS}.{WORKBENCH}'] = "Santa's Workbench"
for k, v in {**MONEY, **ITEMS, **DRONES, **OTHER_NAMES}.items():
    lang[f'item.{NS}.{k}'] = v
for k, v in {'north_pole': 'North Pole', 'candy_kingdom': 'Candy Kingdom', 'coal_realm': 'Coal Realm', 'snow_globe': 'Snow Globe'}.items():
    lang[f'biome.{NS}.{k}'] = v
# Song names, shown by the game's "Now Playing" pop-up (Options, Music & Sounds, Music Toast).
for k, v in {'opening_theme': 'Opening Theme', 'main_theme': 'Main Theme', 'hub_quiet': 'Hub Mix', 'north_pole': 'First Snow', 'candy_kingdom': 'Sugar Sky', 'coal_realm': 'Ember Light', 'krampus': 'Naughty List'}.items():
    lang[f'{NS}.music.{k}'] = 'Million Dollar Christmas - ' + v
write(os.path.join(ASSETS, 'lang', 'en_us.json'), lang)

# ====================================================================================
# MODELS (how blocks and items look)
# ====================================================================================
for b in SIMPLE_BLOCKS:
    write(os.path.join(ASSETS, 'blockstates', b + '.json'), {'variants': {'': {'model': m('block/' + b)}}})
    write(os.path.join(ASSETS, 'models', 'block', b + '.json'), {'parent': 'minecraft:block/cube_all', 'textures': {'all': m('block/' + b)}})
    write(os.path.join(ASSETS, 'items', b + '.json'), {'model': {'type': 'minecraft:model', 'model': m('block/' + b)}})
for b in MACHINES:
    write(os.path.join(ASSETS, 'blockstates', b + '.json'), {'variants': {'': {'model': m('block/' + b)}}})
    write(os.path.join(ASSETS, 'models', 'block', b + '.json'), {'parent': 'minecraft:block/cube_bottom_top',
          'textures': {'top': m(f'block/{b}_top'), 'bottom': m(f'block/{b}_top'), 'side': m(f'block/{b}_side')}})
    write(os.path.join(ASSETS, 'items', b + '.json'), {'model': {'type': 'minecraft:model', 'model': m('block/' + b)}})
# Santa's Workbench: its own top, side and bottom pictures.
write(os.path.join(ASSETS, 'blockstates', WORKBENCH + '.json'), {'variants': {'': {'model': m('block/' + WORKBENCH)}}})
write(os.path.join(ASSETS, 'models', 'block', WORKBENCH + '.json'), {'parent': 'minecraft:block/cube_bottom_top',
      'textures': {'top': m(f'block/{WORKBENCH}_top'), 'bottom': m(f'block/{WORKBENCH}_bottom'), 'side': m(f'block/{WORKBENCH}_side')}})
write(os.path.join(ASSETS, 'items', WORKBENCH + '.json'), {'model': {'type': 'minecraft:model', 'model': m('block/' + WORKBENCH)}})
for i in list(MONEY) + list(ITEMS):
    parent = 'minecraft:item/generated'
    write(os.path.join(ASSETS, 'models', 'item', i + '.json'), {'parent': parent, 'textures': {'layer0': m('item/' + i)}})
    write(os.path.join(ASSETS, 'items', i + '.json'), {'model': {'type': 'minecraft:model', 'model': m('item/' + i)}})

# ====================================================================================
# LOOT TABLES (what a block drops)
# ====================================================================================
def drop_self(block):
    return {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'condition': {'type': 'minecraft:survives_explosion'},
            'entries': [{'type': 'minecraft:item', 'name': m(block)}]}], 'random_sequence': m('blocks/' + block)}


for b in list(SIMPLE_BLOCKS) + list(MACHINES) + [WORKBENCH]:
    write(os.path.join(DATA, 'loot_table', 'blocks', b + '.json'), drop_self(b))
# Holly bushes drop berries, or the bush itself with Silk Touch.
write(os.path.join(DATA, 'loot_table', 'blocks', 'holly_leaves.json'), {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{
    'type': 'minecraft:alternatives', 'children': [
        {'type': 'minecraft:item', 'condition': 'minecraft:tool/can_silk_touch', 'name': m('holly_leaves')},
        {'type': 'minecraft:item', 'name': m('holly_berries'), 'modifier': [
            {'type': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 2}}, {'type': 'minecraft:explosion_decay'}]}]}]}],
    'random_sequence': m('blocks/holly_leaves')})

# ====================================================================================
# TAGS
# ====================================================================================
def tag(folder, name, values, ns_dir=MCDATA):
    write(os.path.join(ns_dir, 'tags', folder, name + '.json'), {'replace': False, 'values': values})


PICKAXE = ['candy_cane_block', 'peppermint_ore', 'gumdrop_ore', 'coal_stone', 'star_ore', 'chocolate_block', 'gingerbread_block'] + list(MACHINES) + \
          ['north_pole_globe', 'candy_globe', 'coal_globe', 'home_globe']
tag('block', 'mineable/pickaxe', [m(b) for b in PICKAXE])
tag('block', 'mineable/shovel', [m('frosting_block')])
tag('block', 'mineable/axe', [m(WORKBENCH)])
tag('block', 'mineable/hoe', [m('holly_leaves')])
tag('block', 'needs_stone_tool', [m('peppermint_ore'), m('coal_stone')] + [m(b) for b in MACHINES])
tag('block', 'needs_iron_tool', [m('gumdrop_ore')])
tag('block', 'needs_diamond_tool', [m('star_ore')])
# Lets ore blobs (ours and vanilla) grow inside gingerbread and coal stone.
tag('block', 'stone_ore_replaceables', [m('gingerbread_block'), m('coal_stone')])
# Lets caves cut through the candy ground.
tag('block', 'overworld_carver_replaceables', [m('gingerbread_block'), m('frosting_block'), m('chocolate_block')])
tag('block', 'nether_carver_replaceables', [m('coal_stone')])
tag('block', 'dirt', [m('frosting_block')])
tag('item', 'money', [m(x) for x in MONEY], ns_dir=DATA)
# Shows the map world type on the Create World screen.
tag('worldgen/world_preset', 'normal', [m('snow_globe')])

# ====================================================================================
# RECIPES
# ====================================================================================
def shaped(name, pattern, key, result, count=1, category='misc'):
    r = {'type': 'minecraft:crafting_shaped', 'category': category, 'key': key, 'pattern': pattern, 'result': {'id': result}}
    if count > 1:
        r['result']['count'] = count
    write(os.path.join(DATA, 'recipe', name + '.json'), r)


def shapeless(name, ingredients, result, count=1, category='misc'):
    r = {'type': 'minecraft:crafting_shapeless', 'category': category, 'ingredients': ingredients, 'result': {'id': result}}
    if count > 1:
        r['result']['count'] = count
    write(os.path.join(DATA, 'recipe', name + '.json'), r)


def smelt(name, ingredient, result):
    for kind, time in (('smelting', 200), ('blasting', 100)):
        write(os.path.join(DATA, 'recipe', f'{name}_from_{kind}.json'),
              {'type': 'minecraft:' + kind, 'category': 'misc', 'cookingtime': time, 'experience': 0.7, 'ingredient': ingredient, 'result': {'id': result}})


money_ids = list(MONEY)

# ---- the drones are NOT crafting table recipes. They are made on Santa's Workbench, whose recipes live in
# ---- the Java file BenchRecipes.java (they need grids bigger than 3 x 3, which data files cannot describe).
shapeless('santas_workbench', ['minecraft:crafting_table', 'minecraft:stick', 'minecraft:stick'], m('santas_workbench'))
# the troll drone: a $1 Drone "painted gold"
shapeless('knockoff_million_dollar_drone', [m('dollar_drone'), 'minecraft:yellow_dye'], m('knockoff_million_dollar_drone'), category='equipment')

# ---- breaking a big bill into ten smaller ones (the Elf Bank does the opposite) ----
money = list(MONEY)
for i in range(1, len(money)):
    shapeless(f'{money[i]}_to_{money[i - 1]}', [m(money[i])], m(money[i - 1]), count=10)

# ---- materials ----
shapeless('candy_cane_from_block', [m('candy_cane_block')], m('candy_cane'), count=2)
shaped('candy_cane_block', ['CC', 'CC'], {'C': m('candy_cane')}, m('candy_cane_block'), category='building')
shapeless('wrapping_paper_from_leaves', ['#minecraft:leaves', '#minecraft:leaves', m('candy_cane')], m('wrapping_paper'), count=4)
shapeless('wrapping_paper_from_paper', ['minecraft:paper', m('candy_cane')], m('wrapping_paper'), count=8)
shapeless('golden_wrapping_paper', [m('wrapping_paper')] * 4 + ['minecraft:gold_ingot', m('star_shard')], m('golden_wrapping_paper'), count=4)
shaped('wooden_toy', ['PP', 'SC'], {'P': '#minecraft:planks', 'S': 'minecraft:stick', 'C': m('candy_cane')}, m('wooden_toy'))
shaped('gingerbread_man', [' G ', 'GGG', 'G G'], {'G': m('gingerbread_block')}, m('gingerbread_man'), count=3)
shaped('nutcracker_toy', [' U ', 'JGJ', ' G '], {'U': m('gumdrop'), 'J': m('jingle_bell'), 'G': m('gingerbread_man')}, m('nutcracker_toy'))
shaped('snow_globe_toy', [' G ', 'GTG', 'SSS'], {'G': 'minecraft:glass', 'T': m('star_shard'), 'S': 'minecraft:snow_block'}, m('snow_globe_toy'))
shapeless('christmas_spirit', [m('candy_cane'), m('peppermint'), m('gingerbread_man'), m('gumdrop'), m('star_shard')], m('christmas_spirit'))
shaped('krampus_bell', [' J ', 'JTJ', 'CCC'], {'J': m('jingle_bell'), 'T': m('star_shard'), 'C': m('coal_stone')}, m('krampus_bell'))
smelt('peppermint', m('peppermint_ore'), m('peppermint'))
smelt('gumdrop', m('gumdrop_ore'), m('gumdrop'))
smelt('star_shard', m('star_ore'), m('star_shard'))

# ---- machines ----
shaped('candy_crusher', ['III', 'IFI', 'CCC'], {'I': 'minecraft:iron_ingot', 'F': 'minecraft:flint', 'C': 'minecraft:cobblestone'}, m('candy_crusher'))
shaped('gift_wrapper', ['WWW', 'PTP', 'PPP'], {'W': '#minecraft:wool', 'T': 'minecraft:crafting_table', 'P': '#minecraft:planks'}, m('gift_wrapper'))
shaped('santas_mailbox', ['III', 'ICI', 'IXI'], {'I': 'minecraft:iron_ingot', 'C': 'minecraft:chest', 'X': m('candy_cane')}, m('santas_mailbox'))
shaped('elf_bank', ['GGG', 'GCG', 'III'], {'G': 'minecraft:gold_ingot', 'C': 'minecraft:chest', 'I': 'minecraft:iron_ingot'}, m('elf_bank'))

# ---- travel globes ----
shaped('north_pole_globe', ['GGG', 'GSG', 'PPP'], {'G': 'minecraft:glass', 'S': 'minecraft:snowball', 'P': '#minecraft:planks'}, m('north_pole_globe'))
shaped('candy_globe', ['GGG', 'GXG', 'P$P'], {'G': 'minecraft:glass', 'X': m('peppermint'), 'P': '#minecraft:planks', '$': m('dollar_100')}, m('candy_globe'))
shaped('coal_globe', ['GGG', 'GXG', 'P$P'], {'G': 'minecraft:glass', 'X': m('nutcracker_toy'), 'P': '#minecraft:planks', '$': m('dollar_10000')}, m('coal_globe'))
shaped('home_globe', ['GGG', 'GXG', 'PPP'], {'G': 'minecraft:glass', 'X': 'minecraft:compass', 'P': '#minecraft:planks'}, m('home_globe'))

# ====================================================================================
# WORLD GENERATION
# ====================================================================================
WG = os.path.join(DATA, 'worldgen')
GROUND = ['minecraft:grass_block', 'minecraft:snow_block', 'minecraft:dirt', 'minecraft:podzol', 'minecraft:coarse_dirt', m('frosting_block')]


def on_ground_filter(blocks=GROUND):
    return {'type': 'minecraft:block_predicate_filter', 'predicate': {'type': 'minecraft:all_of', 'predicates': [
        {'type': 'minecraft:matching_block_tag', 'tag': 'minecraft:air'},
        {'type': 'minecraft:matching_blocks', 'blocks': blocks, 'offset': [0, -1, 0]}]}}


def spread(n):
    t = {'type': 'minecraft:trapezoid', 'max': n, 'min': -n, 'plateau': 0}
    return {'type': 'minecraft:offset', 'x': t, 'y': {'type': 'minecraft:trapezoid', 'max': 3, 'min': -3, 'plateau': 0}, 'z': t}


def ore_feature(name, block, size):
    write(os.path.join(WG, 'feature', name + '.json'), {'type': 'minecraft:ore', 'discard_chance_on_air_exposure': 0.0, 'size': size,
          'targets': [{'state': block, 'target': {'predicate_type': 'minecraft:tag_match', 'tag': 'minecraft:stone_ore_replaceables'}}]})


def ore_placed(name, count, lo, hi):
    write(os.path.join(WG, 'placed_feature', name + '.json'), {'feature': m(name), 'placement': [
        {'type': 'minecraft:count', 'count': count}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:uniform', 'max_inclusive': {'absolute': hi}, 'min_inclusive': {'absolute': lo}}},
        {'type': 'minecraft:biome'}]})


# ---- candy cane poles (North Pole and Candy Kingdom) ----
write(os.path.join(WG, 'feature', 'candy_cane_pole.json'), {'type': 'minecraft:block_column',
      'allowed_placement': {'type': 'minecraft:matching_block_tag', 'tag': 'minecraft:air'}, 'direction': 'up',
      'layers': [{'height': {'type': 'minecraft:uniform', 'min_inclusive': 3, 'max_inclusive': 7}, 'provider': {'id': m('candy_cane_block')}}],
      'prioritize_tip': False})
write(os.path.join(WG, 'placed_feature', 'candy_cane_poles.json'), {'feature': m('candy_cane_pole'), 'placement': [
    {'type': 'minecraft:count', 'count': 3}, {'type': 'minecraft:in_square'}, {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'},
    {'type': 'minecraft:biome'}, on_ground_filter()]})

# ---- holly bushes (North Pole) ----
write(os.path.join(WG, 'feature', 'holly_bush.json'), {'type': 'minecraft:simple_block', 'to_place': {'id': m('holly_leaves')}})
write(os.path.join(WG, 'placed_feature', 'holly_bushes.json'), {'feature': m('holly_bush'), 'placement': [
    {'type': 'minecraft:rarity_filter', 'chance': 2}, {'type': 'minecraft:in_square'}, {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'},
    {'type': 'minecraft:biome'}, {'type': 'minecraft:count', 'count': 14}, spread(4), on_ground_filter()]})

# ---- ores ----
ore_feature('ore_peppermint', m('peppermint_ore'), 7)
ore_placed('ore_peppermint', 16, 0, 110)
ore_feature('ore_gumdrop', m('gumdrop_ore'), 8)
ore_placed('ore_gumdrop', 18, -32, 128)
ore_feature('ore_star', m('star_ore'), 4)
ore_placed('ore_star', 5, 8, 120)
ore_feature('ore_ember', 'minecraft:glowstone', 7)      # glowstone lumps light up the Coal Realm
ore_placed('ore_ember', 16, 8, 120)
ore_feature('ore_coal_vein', 'minecraft:coal_block', 9)
ore_placed('ore_coal_vein', 6, 8, 120)

# ---- gumdrop trees (Candy Kingdom): a candy cane trunk with a gumdrop top ----
for color in ('red', 'green'):
    write(os.path.join(WG, 'feature', f'gumdrop_tree_{color}.json'), {
        'type': 'minecraft:tree', 'below_trunk_provider': {'type': 'minecraft:rule_based', 'rules': []}, 'decorators': [],
        'foliage_placer': {'type': 'minecraft:blob_foliage_placer', 'height': 3, 'offset': 0, 'radius': 2},
        'foliage_provider': {'id': m(f'gumdrop_block_{color}')}, 'ignore_vines': True,
        'minimum_size': {'type': 'minecraft:two_layers_feature_size'},
        'trunk_placer': {'type': 'minecraft:straight_trunk_placer', 'base_height': 4, 'height_rand_a': 2, 'height_rand_b': 0},
        'trunk_provider': {'id': m('candy_cane_block')}})
    write(os.path.join(WG, 'placed_feature', f'gumdrop_trees_{color}.json'), {'feature': m(f'gumdrop_tree_{color}'), 'placement': [
        {'type': 'minecraft:count', 'count': 1}, {'type': 'minecraft:in_square'}, {'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': 0},
        {'type': 'minecraft:heightmap', 'heightmap': 'OCEAN_FLOOR'}, {'type': 'minecraft:biome'}, on_ground_filter([m('frosting_block')])]})

# ---- biomes ----
def spawns(biome, monsters, creatures):
    args = biome['attributes']['minecraft:gameplay/natural_mob_spawns']['argument']
    args['spawn_costs'] = {}
    args['spawns_by_category'] = {'monster': [{'type': 'minecraft:' + n, 'count': c, 'weight': w} for (n, c, w) in monsters],
                                  'creature': [{'type': 'minecraft:' + n, 'count': c, 'weight': w} for (n, c, w) in creatures]}


# North Pole: the vanilla snowy taiga, plus candy cane poles, holly bushes and peppermint ore.
np = vanilla('worldgen/biome/snowy_taiga.json')
np['features'][6].append(m('ore_peppermint'))
np['features'][9] += [m('candy_cane_poles'), m('holly_bushes')]
spawns(np, [('zombie', 4, 100), ('skeleton', 4, 60), ('stray', 4, 60), ('creeper', 4, 50), ('spider', 4, 50), ('enderman', 1, 5)],
       [('sheep', 4, 12), ('pig', 4, 8), ('chicken', 4, 8), ('cow', 4, 8), ('rabbit', 3, 6), ('fox', 2, 6), ('polar_bear', 1, 2)])
write(os.path.join(WG, 'biome', 'north_pole.json'), np)

# Candy Kingdom: warm, no rain, pink sky, chocolate coloured water.
ck = vanilla('worldgen/biome/snowy_taiga.json')
ck['has_precipitation'] = False
ck['temperature'] = 0.8
ck['downfall'] = 0.4
ck['effects'] = {'water_color': '#5b3413'}
ck['attributes']['minecraft:visual/sky_color'] = '#ff9fd0'
ck['attributes']['minecraft:visual/fog_color'] = '#ffd6ec'
ORES = [o for o in np['features'][6] if o.startswith('minecraft:ore_') and not any(s in o for s in ('dirt', 'gravel', 'granite', 'diorite', 'andesite', 'tuff'))]
ck['features'] = [[], [], [], [], [], [], ORES + [m('ore_gumdrop'), m('ore_peppermint')], [], [],
                  [m('gumdrop_trees_red'), m('gumdrop_trees_green'), m('candy_cane_poles')], []]
spawns(ck, [('husk', 4, 100), ('skeleton', 4, 80), ('creeper', 4, 40), ('witch', 1, 10), ('slime', 4, 60)], [('rabbit', 3, 10), ('chicken', 4, 10)])
write(os.path.join(WG, 'biome', 'candy_kingdom.json'), ck)

# Coal Realm: based on the Nether's soul sand valley (ash in the air, dark fog).
cr = vanilla('worldgen/biome/soul_sand_valley.json')
cr['attributes']['minecraft:visual/fog_color'] = '#2a1416'
cr['features'] = [[], [], [], [], [], [], [m('ore_star'), m('ore_ember'), m('ore_coal_vein')], [], [], [], []]
spawns(cr, [('wither_skeleton', 4, 60), ('blaze', 2, 10), ('magma_cube', 3, 20), ('skeleton', 4, 40)], [])
write(os.path.join(WG, 'biome', 'coal_realm.json'), cr)

# Snow Globe: the empty biome around the hub. It snows, and nothing ever spawns.
sg = vanilla('worldgen/biome/the_void.json')
sg['has_precipitation'] = True
sg['temperature'] = 0.0
sg['features'] = [[] for _ in sg['features']]
write(os.path.join(WG, 'biome', 'snow_globe.json'), sg)

# ---- soundtrack: each biome names the song the game plays there ----
# min_delay and max_delay are the quiet gap between plays, in ticks (20 ticks = 1 second).
MUSIC_MIN_DELAY = 600
MUSIC_MAX_DELAY = 2400
# The Snow Globe hub is special: its songs (the opening theme first, then a shuffle of the opening theme and
# the main theme) are started by the mod itself, in HubMusic.java, because the game's own music player cannot
# be told which song comes first. So the hub biome names a one second silent clip here, with a very long gap,
# which keeps the game's normal music quiet in the hub.
QUIET_DELAY = 24000
SONGS = {'opening_theme': 'Opening Theme', 'main_theme': 'Main Theme', 'hub_quiet': 'Hub Mix', 'north_pole': 'First Snow',
         'candy_kingdom': 'Sugar Sky', 'coal_realm': 'Ember Light', 'krampus': 'Naughty List'}
BIOME_SONG = {'snow_globe': 'hub_quiet', 'north_pole': 'north_pole', 'candy_kingdom': 'candy_kingdom', 'coal_realm': 'coal_realm'}
for biome_name, song in BIOME_SONG.items():
    path = os.path.join(WG, 'biome', biome_name + '.json')
    with open(path) as f:
        biome = json.load(f)
    quiet = song == 'hub_quiet'
    biome.setdefault('attributes', {})['minecraft:audio/background_music'] = {'default': {
        'sound': m('music.' + song), 'min_delay': QUIET_DELAY if quiet else MUSIC_MIN_DELAY,
        'max_delay': QUIET_DELAY if quiet else MUSIC_MAX_DELAY, 'replace_current_music': True}}
    write(path, biome)
# The list of sound files. "stream" makes the game read a long song bit by bit instead of all at once.
write(os.path.join(ASSETS, 'sounds.json'), {'music.' + k: {'sounds': [{'name': m('music/' + k), 'stream': True}]} for k in SONGS})
# The title screen: the game's own "menu music" list is replaced by the opening theme, so it is the first song you hear.
write(os.path.join(ASSETS, '..', 'minecraft', 'sounds.json'), {'music.menu': {'replace': True, 'sounds': [{'name': m('music/opening_theme'), 'stream': True}]}})

# ---- what the ground is made of ----
def block_rule(b):
    return {'type': 'minecraft:block', 'result_state': b}


write(os.path.join(WG, 'material_rule', 'candy_kingdom.json'), {'type': 'minecraft:sequence', 'sequence': [
    'minecraft:bedrock_floor',
    {'type': 'minecraft:condition', 'if_true': {'type': 'minecraft:above_preliminary_surface'}, 'then_run': {'type': 'minecraft:sequence', 'sequence': [
        {'type': 'minecraft:condition', 'if_true': 'minecraft:on_floor', 'then_run': {'type': 'minecraft:sequence', 'sequence': [
            {'type': 'minecraft:condition', 'if_true': 'minecraft:not_underwater', 'then_run': block_rule(m('frosting_block'))},
            block_rule(m('chocolate_block'))]}}]}},
    block_rule(m('gingerbread_block'))]})
write(os.path.join(WG, 'material_rule', 'coal_realm.json'), {'type': 'minecraft:sequence', 'sequence': [
    'minecraft:bedrock_floor', 'minecraft:bedrock_roof',
    {'type': 'minecraft:condition', 'if_true': 'minecraft:under_floor', 'then_run': {'type': 'minecraft:condition',
     'if_true': {'type': 'minecraft:noise_threshold', 'max_threshold': 1.7976931348623157e+308, 'min_threshold': 0.25, 'noise': 'minecraft:patch'},
     'then_run': block_rule('minecraft:blackstone')}},
    block_rule(m('coal_stone'))]})

# ---- terrain shape: copies of the vanilla overworld and nether shapes, with our ground ----
# Candy Kingdom uses the "large biomes" shape, so it does not look like a copy of the North Pole.
ns_ck = vanilla('worldgen/noise_settings/large_biomes.json')
ns_ck['material_rule'] = m('candy_kingdom')
write(os.path.join(WG, 'noise_settings', 'candy_kingdom.json'), ns_ck)
ns_cr = vanilla('worldgen/noise_settings/nether.json')
ns_cr['material_rule'] = m('coal_realm')
write(os.path.join(WG, 'noise_settings', 'coal_realm.json'), ns_cr)

# ---- dimension types ----
write(os.path.join(DATA, 'dimension_type', 'north_pole.json'), vanilla('dimension_type/overworld.json'))
write(os.path.join(DATA, 'dimension_type', 'candy_kingdom.json'), vanilla('dimension_type/overworld.json'))
dt_cr = vanilla('dimension_type/the_nether.json')
dt_cr['coordinate_scale'] = 1.0
dt_cr['attributes']['minecraft:gameplay/piglins_zombify'] = True
write(os.path.join(DATA, 'dimension_type', 'coal_realm.json'), dt_cr)


# ---- the three dimensions ----
def dimension(name, settings):
    write(os.path.join(DATA, 'dimension', name + '.json'), {'type': m(name), 'generator': {'type': 'minecraft:noise',
          'biome_source': {'type': 'minecraft:fixed', 'biome': m(name)}, 'settings': settings}})


dimension('north_pole', 'minecraft:overworld')
dimension('candy_kingdom', m('candy_kingdom'))
dimension('coal_realm', m('coal_realm'))

# ---- the "Christmas Snow Globe" world type: an empty overworld (the hub is built by the mod), normal Nether and End ----
preset = vanilla('worldgen/world_preset/normal.json')
preset['dimensions']['minecraft:overworld'] = {'type': 'minecraft:overworld', 'generator': {'type': 'minecraft:flat', 'settings': {
    'biome': m('snow_globe'), 'features': False, 'lakes': False, 'layers': [{'block': 'minecraft:air', 'height': 1}], 'structure_overrides': []}}}
write(os.path.join(WG, 'world_preset', 'snow_globe.json'), preset)

# ---- the 3D drone: one shared shape, one colour texture per drone (see make_drone.py) ----
import make_drone
make_drone.install(ASSETS)

# The troll drone looks exactly like the $1,000,000 drone.
write(os.path.join(ASSETS, 'items', 'knockoff_million_dollar_drone.json'), {'model': {'type': 'minecraft:model', 'model': m('item/million_dollar_drone')}})

# ---- the boss: the walker mech, its spinning blades and its colour texture (see make_boss.py) ----
import make_boss
make_boss.install(ASSETS)

# ====================================================================================
# ACHIEVEMENTS (the game calls them advancements). They get their own tab in the Advancements screen.
# ====================================================================================
def achievement(name, parent, icon, title, description, frame='task', item=None, hidden=False):
    """item = the item that earns it when it lands in the inventory. No item = the mod hands it out
    itself (see Achievements.java), through a criterion called "done" that can never happen on its own."""
    if item:
        criteria = {'done': {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': item}]}}}
    else:
        criteria = {'done': {'trigger': 'minecraft:impossible'}}
    a = {'display': {'icon': {'id': icon}, 'title': title, 'description': description, 'frame': frame,
                     'show_toast': True, 'announce_to_chat': True, 'hidden': hidden},
         'criteria': criteria, 'requirements': [['done']]}
    if parent:
        a['parent'] = m(parent)
    write(os.path.join(DATA, 'advancement', name + '.json'), a)


# The first one opens the tab. It is given the moment you join (the "tick" trigger fires at once).
write(os.path.join(DATA, 'advancement', 'root.json'), {
    'display': {'icon': {'id': m('million_dollar_drone')}, 'title': 'Million Dollar Christmas',
                'description': 'Seven AVEMs. One million dollars. Made by Fishcake #84134',
                'background': m('block/candy_cane_block'), 'frame': 'task', 'show_toast': False, 'announce_to_chat': False},
    'criteria': {'done': {'trigger': 'minecraft:tick'}}, 'requirements': [['done']]})

# One for every drone, each leading to the next.
DRONE_ACHIEVEMENTS = [
    ('It Cost One Dollar', "Build the $1 AVEM on Santa's Workbench.", 'task'),
    ('Sugar Powered', 'Build the $10 Candy Cane AVEM.', 'task'),
    ('Cold Shot', 'Build the $100 Frostbite AVEM.', 'task'),
    ('Fresh From The Oven', 'Build the $1,000 Gingerbread AVEM.', 'task'),
    ('Jingle All The Way', 'Build the $10,000 Jingle Bell AVEM.', 'goal'),
    ('Follow The Star', 'Build the $100,000 North Star AVEM.', 'goal'),
    ('One Million Dollars', 'Build the $1,000,000 Christmas AVEM.', 'challenge'),
]
drone_ids = list(DRONES)
for i, (title, description, frame) in enumerate(DRONE_ACHIEVEMENTS):
    achievement(drone_ids[i], 'root' if i == 0 else drone_ids[i - 1], m(drone_ids[i]), title, description, frame, item=m(drone_ids[i]))

# The rest. The names must match the list in Achievements.java.
achievement('first_shot', 'dollar_drone', 'minecraft:redstone', 'Pew', 'Fire the laser: left click while holding an AVEM.')
achievement('charged_shot', 'first_shot', 'minecraft:blaze_powder', 'Fully Charged', 'Hold right click until the bar is full, then let go.')
achievement('wingman', 'dollar_drone', 'minecraft:elytra', 'Wingman', 'Send an AVEM out to fly beside you: sneak + right click.')
achievement('bigger_bench', 'root', m('santas_workbench'), 'Room To Work', "Grow Santa's Workbench to 4 x 4.")
achievement('biggest_bench', 'bigger_bench', m('santas_workbench'), 'Six By Six', "Grow Santa's Workbench all the way to 6 x 6.", 'goal')
achievement('not_halloween', 'root', m('candy_cane'), "It Isn't Halloween", 'Eat your own candy. Santa noticed.')
achievement('krampus_down', 'root', m('krampus_horn'), 'Naughty List: Cleared', 'Defeat RX 8 in the Coal Realm.', 'challenge')
achievement('totally_real', 'root', m('knockoff_million_dollar_drone'), 'Totally Real', 'Own a $1,000,000 AVEM. Sort of.', item=m('knockoff_million_dollar_drone'), hidden=True)

count = sum(len(files) for _, _, files in os.walk(RES))
print('resource files:', count)

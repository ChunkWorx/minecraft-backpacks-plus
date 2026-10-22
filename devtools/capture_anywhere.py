"""Photograph the worn bag's panel beside every other screen showing the player's inventory (D-0038).

Requires the muted network server (`runNetworkServer`) and the driver client (`runNetworkDriver`),
as capture_chest.py. Each screen is opened by the server (`block`, `trader`, `horse`) with the
Expedition bag worn at 1280x720 GUI scale 2 (640x360) and scale 3 (427x240), at 960x720 scale 3
(320x240, under the width panel and screen need side by side: no panel), then with the Basic bag
at 640x360 and with no bag. Screenshots land in run/network-driver/screenshots.

Never sends the driver's `focus` op (see capture_chest.py).
"""
import sys

from capture_inventory import ready, shot, wait_for
from network_control import command, read

SIZES: tuple[tuple[int, int, int, str], ...] = ((1280, 720, 2, '640x360'), (1280, 720, 3, '427x240'), (960, 720, 3, '320x240'))
# (fixture op, its arguments, the screen class the driver should report, the name in the file)
SCREENS: tuple[tuple[str, dict, str, str], ...] = (
    ('block', {'id': 'minecraft:furnace'}, 'FurnaceScreen', 'furnace'),
    ('block', {'id': 'minecraft:hopper'}, 'HopperScreen', 'hopper'),
    ('block', {'id': 'minecraft:dispenser'}, 'DispenserScreen', 'dispenser'),
    ('block', {'id': 'minecraft:shulker_box'}, 'ShulkerBoxScreen', 'shulker'),
    ('block', {'id': 'minecraft:brewing_stand'}, 'BrewingStandScreen', 'brewing'),
    ('block', {'id': 'minecraft:anvil'}, 'AnvilScreen', 'anvil'),
    ('block', {'id': 'minecraft:enchanting_table'}, 'EnchantmentScreen', 'enchanting'),
    ('block', {'id': 'minecraft:smithing_table'}, 'SmithingScreen', 'smithing'),
    ('block', {'id': 'minecraft:grindstone'}, 'GrindstoneScreen', 'grindstone'),
    ('block', {'id': 'minecraft:stonecutter'}, 'StonecutterScreen', 'stonecutter'),
    ('block', {'id': 'minecraft:loom'}, 'LoomScreen', 'loom'),
    ('block', {'id': 'minecraft:cartography_table'}, 'CartographyTableScreen', 'cartography'),
    ('block', {'id': 'minecraft:beacon'}, 'BeaconScreen', 'beacon'),
    ('block', {'id': 'minecraft:crafter'}, 'CrafterScreen', 'crafter'),
    ('block', {'id': 'minecraft:smoker'}, 'SmokerScreen', 'smoker'),
    ('trader', {}, 'MerchantScreen', 'trader'),
    ('horse', {}, 'HorseInventoryScreen', 'donkey'),
)

def screen(op: str, args: dict, kind: str, name: str, sizes=SIZES) -> None:
    for width, height, scale, size in sizes:
        command('driver', 'hud', width=width, height=height, arm='RIGHT', attack='HOTBAR', scale=scale)
        command('server', op, **args)
        wait_for(lambda: read('driver').get('screen') == kind, f'The {name} screen did not open: {read("driver").get("screen")}')
        shot(f'anywhere-{name}-{size}.png')
        command('driver', 'close')
        wait_for(lambda: read('driver').get('screen') == '', f'The {name} screen did not close')

def capture(only: set[str]) -> None:
    ready()
    command('server', 'seed')
    command('server', 'wear', tier='expedition')
    for op, args, kind, name in SCREENS:
        if not only or name in only:
            screen(op, args, kind, name)
    command('server', 'wear', tier='basic')
    for op, args, kind, name in SCREENS[:2]:
        screen(op, args, kind, name + '-basic', SIZES[:1])
    command('server', 'holdBag')  # the worn bag into the hotbar: none worn
    screen(*SCREENS[0][:3], 'furnace-none', SIZES[:1])

if __name__ == '__main__':
    capture(set(sys.argv[1:]))

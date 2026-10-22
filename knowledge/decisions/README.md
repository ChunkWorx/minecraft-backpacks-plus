# Decisions

- [D-0001](D-0001.md): Separate Backpacks+ mod with visible gear mounts and a staged migration.
- [D-0002](D-0002.md): Dedicated mounts, focused storage/equipment scope and an in-depth design interview.
- [D-0003](D-0003.md): Reject nested storage containers and carry the held bag by its top strap.
- [D-0004](D-0004.md): Rustic survival styling and visible tier progression; references are inspiration only.
- [D-0005](D-0005.md): Three crafted stages named Basic, Reinforced and Expedition.
- [D-0006](D-0006.md): Working ordinary storage capacities of 9, 18 and 36 slots, excluding mounts.
- [D-0007](D-0007.md): Two, three and four dedicated mounts by tier, split between long gear and small items.
- [D-0008](D-0008.md): Persistent gear bar; backpack mounts act as independent quick slots with direct release-G swaps.
- [D-0009](D-0009.md): Implementation authorized; early real-game third-person animation review and Fresh Animations compatibility.
- [D-0010](D-0010.md): Permit utility blocks while preventing nested portable storage.
- [D-0011](D-0011.md): Horizontal gear row at every GUI size; correct the unintended vertical fallback.
- [D-0012](D-0012.md): Approved rustic materials, escalating crafting costs, safe upgrades and sixteen canvas dyes.
- [D-0013](D-0013.md): Simplify the busy material pass into quiet, coarse pixel textures.
- [D-0014](D-0014.md): Restore original vanilla materials while retaining recipes and canvas dyes; supersedes D-0012/D-0013 artwork.
- [D-0015](D-0015.md): Optional Luminance integration for equipped and hand-carried mount lights.
- [D-0016](D-0016.md): Torch and lantern mounts use visible placed-block proportions and clear the outer pocket.
- [D-0017](D-0017.md): Optional Curios back slot, exact-source storage, visibility and shared-key priority.
- [D-0018](D-0018.md): Remove existing legacy bags without replacement grants; preserve their stored items.
- [D-0019](D-0019.md): Discard legacy backpack contents as well; preserve Stowed holsters separately.
- [D-0020](D-0020.md): Distinct Quick Slot uses hip/pocket-verse presentation while a backpack is visible.
- [D-0021](D-0021.md): Elytra hides worn bags and mounts; storage, controls, light and held bags remain available.

- [D-0022](D-0022.md): Coordinated release authorized; preserve approved visuals and vehicle handling.

- [D-0023](D-0023.md): Explicit held/mount deposits, consistent size rejection and vanilla hotbar HUD frames.

- [D-0024](D-0024.md): Releasing G commits the highlighted cell, wheel or no wheel; a deposit is never the default.

- [D-0025](D-0025.md): G is the bag's key alone (no bag, nothing); the mount row closes up beside the hotbar before it lifts; the ammo counter asks Backpacks+ where the gesture is.

- [D-0026](D-0026.md): Projectiles in a backpack count for the weapon in hand: lent as a marked copy, debited from the bag when the shot is taken, the arrow unmarked.

- [D-0027](D-0027.md): The worn bag's cells sit on the player's own inventory screen, in a panel to its left, shift-click into the bag first.

- [D-0028](D-0028.md): The bag panel and the vanilla layout are laid out as one, half a panel right of vanilla; the open recipe book stands beside the panel only where panel, tabs, book and screen all fit, else it takes the room and the panel yields; EMI keeps off the panel.

- [D-0029](D-0029.md): Picked-up items and arrows go into the bags too, placed as one inventory: the inventory's stacks, the bags' stacks, an empty inventory slot, an empty bag cell; never a mount.

- [D-0030](D-0030.md): The worn bag's panel beside every vanilla chest screen; shift-click from the chest fills the inventory before the bag, from the inventory into the chest as before.

- [D-0031](D-0031.md): The worn bag's panel on the creative inventory tab, laid out half a panel right; the server takes a creative player's edits of the cells under the bag's rules.

- [D-0032](D-0032.md): Backpacks+ is a provider of the Carried protocol: every carried bag's storage cells (never mounts), worn first; pickups (D-0029) and lent ammo (D-0026) move into Carried, which now pays for a loan by what the copy lost (Create's potato cannon fired a bag's potatoes for free).

- [D-0033](D-0033.md): The worn bag's cells and panel at the crafting table (Rusty's option b); EMI counts and fills from the bag's cells at the table and on the inventory screen; registrar "5".

- [D-0034](D-0034.md): A packed vehicle (Vanilla Wheels' `vehicle`, its chest in a cargo component) is portable storage and never goes into a bag.

- [D-0035](D-0035.md): A bundle rides in a bag (Rusty); what it carries must be what a bag could hold, and a bag goes into no bundle. Supersedes D-0010 for bundles.

- [D-0036](D-0036.md): The client's view of the bag's cells follows the menu's slot sync and is seeded from the bag only when a different bag is worn; a sync of the bag replaced it, and under a ping the creative screen sent that older view back as edits (Bobandy_'s emptied bag, 2026-10-06).

- [D-0037](D-0037.md): A bag takes what the inventory takes; storage is named, never inferred from a component: the only refusals are a bag, what fits in no container item, the `forbidden_containers` tag and a block picked up with its inventory (Rusty's keyring and atlas).

- [D-0038](D-0038.md): The worn bag's panel beside every screen that shows the player's whole inventory: the cells added in `initMenu` and, on the client, when the server's contents say so; the bag as the inventory's overflow at shift-click, a cell's stack going where the menu sends one from the inventory; the screen half a panel right after its own layout, the vanilla screens that centre by the width reading it wider outside their layout. Supersedes D-0030's rejection of every container screen.

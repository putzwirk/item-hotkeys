# Item Hotkeys

Client-side hotkeys for items in your inventory. Hover an item in any container or inventory screen, press `Ctrl+<key>` or `Ctrl+<mouse button>`, and the item is bound to that key for use in-game.

## Versions

Each supported Minecraft version lives in its own folder with its own Gradle project and build output:

| Minecraft | Folder | Loaders |
|-----------|--------|---------|
| 1.21.1 | `1.21.1/` | Fabric, NeoForge |
| 1.20.1 | `1.20.1/` | Fabric, Forge |
| 1.19.2 | `1.19.2/` | Fabric, Forge |

Per-version usage, compatibility, and build details are in each folder's `README.md`.

## Features

- Bind items to keyboard keys and mouse buttons from the inventory screen; rebind or clear with the same gesture.
- Swap weapons and tools into the main hand and back on release.
- Toggle blocks and offhand items in the offhand.
- Equip armor and accessories from Curios (Forge/NeoForge), Trinkets and Artifacts (Fabric), including multiple slots sharing one hotkey.
- Hold-to-use food and potions; instant-use items consume once per press.
- Hold-to-charge bows, crossbows, and modded ranged weapons; release fires or loads and swaps the item back.
- Cast and reel fishing rods with the same press-and-release flow.
- Two-handed weapons redirect offhand hotkeys into the main hand.
- Swap history persists per world and player across logout and login.
- Compatibility with ProgressiveInventory Curios staging and yyz's Backpack storage slots.
- Hotkey labels render in matching slots; bindings persist in `config/item_hotkeys.json`.

## Controls

| Action | Gesture |
|--------|---------|
| Bind item under cursor | `Ctrl` + key or mouse button (hover item in an inventory screen) |
| Clear binding | `Ctrl` + right mouse button on the bound item |
| Use bound item | Press the bound key or mouse button in-game |

Bindable keys include A-Z, F1-F12, numpad keys and symbols, and mouse buttons M3-M8. Bindings on keys that conflict with movement or inventory controls are stored as Shift-required bindings.

## Building

Requirements: Java 21 for 1.21.1, Java 17 for 1.20.1 and 1.19.2.

```bash
cd 1.20.1
./gradlew build
```

Build outputs live under each version folder's `fabric/build/libs` and loader build folder (`neoforge/build/libs` or `forge/build/libs`).

## Automated tests

`scripts/test-all.sh` builds all three versions, validates each loader jar (metadata, mixins, refmap for Forge), and launches each dev client to confirm the mod loads without mixin errors.

```bash
./scripts/test-all.sh
./scripts/test-all.sh --build-only
```

Client smoke tests need a display; the script uses `xvfb-run` when available and no display is set.

## Git worktrees

The `1.20.1` and `1.19.2` branches are checked out as worktrees alongside the repository:

- `../item-hotkeys-worktrees/1.20.1` — branch `1.20.1`
- `../item-hotkeys-worktrees/1.19.2` — branch `1.19.2`

The port branches are also merged into `main`, so all three version folders are present on `main`.

## Configuration

- `config/item_hotkeys.json` stores key bindings.
- `config/item_hotkeys_swaps.json` stores persisted swap state per world and player.

## License

MIT

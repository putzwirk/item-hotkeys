# Item Hotkeys

Client-side hotkeys for items in your inventory. Hover an item in any container or inventory screen, press `Ctrl+<key>` or `Ctrl+<mouse button>`, and the item is bound to that key for use in-game.

Supports Minecraft 1.21.1 on Fabric and NeoForge.

## Features

- Bind items to keyboard keys and mouse buttons from the inventory screen; rebind or clear with the same gesture.
- Swap weapons and tools into the main hand and back on release.
- Toggle blocks and offhand items in the offhand.
- Equip armor and accessories from Curios (NeoForge), Trinkets and Artifacts (Fabric), including multiple slots sharing one hotkey.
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

## Installation

1. Install Fabric Loader or NeoForge for Minecraft 1.21.1.
2. Drop the matching jar from the [Releases](../../releases) page into your `mods` folder.
   - Fabric: `item_hotkeys-fabric-1.21.1-*.jar`
   - NeoForge: `item_hotkeys-neoforge-1.21.1-*.jar`
3. Optional compatibilities activate automatically when the matching mod is installed:
   - Curios, ProgressiveInventory (NeoForge)
   - Trinkets, Artifacts (Fabric)
   - yyz's Backpack (Fabric and NeoForge)

## Building

Requirements: Java 21.

```bash
./gradlew build
```

Build outputs:

- `fabric/build/libs/item_hotkeys-fabric-1.21.1-1.0.0+1.21.1.jar`
- `neoforge/build/libs/item_hotkeys-neoforge-1.21.1-1.0.0+1.21.1.jar`

## Configuration

- `config/item_hotkeys.json` stores key bindings.
- `config/item_hotkeys_swaps.json` stores persisted swap state per world and player.

## License

MIT

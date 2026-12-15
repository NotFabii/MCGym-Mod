<p align="center">
  <img src="docs/logo.png" width="140" alt="MCGym Logo" />
</p>

<h1 align="center">MCGym Singleplayer Bots (Fabric 1.21.11)</h1>

<p align="center">
  Spawn neural-network Minecraft PvP bots trained with <a href="https://github.com/NotFabii/MCSim">MCSim</a> &amp; <a href="https://github.com/NotFabii/MCGym-PPO">MCGym-PPO</a> directly inside your <strong>Singleplayer</strong> worlds — complete with a dark-glass Control UI, live HUD, keybinds, and pure-Java inference (&lt;0.35 ms/tick, zero native dependencies).
</p>

---

## Singleplayer-Only & Anti-Cheat Guarantees

This mod is strictly designed for offline practice and AI showcases:

- **Zero Multiplayer Support:** Declared `"environment": "client"` and guarded on both the client (`hasSingleplayerServer() && isLocalServer() && getCurrentServer() == null`) and integrated server (`!isDedicatedServer() && isSingleplayer() && isSingleplayerOwner(...)`). Connecting to any multiplayer server locks all UI controls and disables keybinds.
- **Zero Local Player Takeover:** The mod never writes to `Minecraft.player` inputs, movement, or camera angles. Policies exclusively control separate server-side `ServerPlayer` NPC entities spawned in your local world.
- **No Bundled Models:** Trained `.mcgym` weights are not distributed in this repository. Load your own models exported from [MCGym-PPO](https://github.com/NotFabii/MCGym-PPO).

---

## Supported Kits

| Kit | Observation Dim | Action Heads | Loadout |
| :--- | :---: | :---: | :--- |
| **Sword (MCTiers)** | 44 | 8 | Diamond Sword, Full Diamond Armor |
| **Axe & Shield** | 76 | 10 | Diamond Sword & Axe, Crossbow, Bow, 6 Arrows, Offhand Shield |
| **DiaPot (MCTiers)** | 76 | 10 | Sharp V Diamond Sword, Prot IV Armor, 28× Heal II, 3× Speed II, 3× Strength II, Golden Carrots |
| **ElyMace** | 108 | 11 | Sharp V Netherite Sword & Axe, Density V + Wind Burst I Mace, Breach IV Mace, Elytra/Chestplate Swap, 64 Wind Charges, 16 Pearls, 16 Gapples, 2 Totems, Shield |
| **Stun Showcase** | 108 | 11 | Flight Duration 3 Firework Rockets, Density V + Wind Burst II Mace, Netherite Axe, Elytra/Chestplate Swap, optional 0.5s Fast Shield Disable |

---

## Installation

1. Install **Fabric Loader** (`>=0.16.0`) and **Fabric API** for **Minecraft `1.21.11`**.
2. Download `mcgym-bots-1.0.5+1.21.11.jar` from the [Releases](https://github.com/NotFabii/MCGym-Mod/releases) page and place it in your `mods/` folder.
3. Place your exported `.mcgym` policy files inside `<minecraft_dir>/config/mcgym/models/` (you can click **Open Folder** directly inside the in-game menu).
4. Join any **Singleplayer** world and press **`G`**. You can pre-equip your chosen kit, rearrange your hotbar/offhand to your preference, click **Save Layout** (saved per kit), adjust **Spawn Distance** (`28m` default), and then spawn the bot.

---

## Default Keybinds

All keybinds are rebindable in Minecraft Controls under **MCGym Singleplayer Bots**:

| Key | Action |
| :---: | :--- |
| **`G`** | Open / Close Bot Control Menu |
| **`B`** | Quick Spawn Bot in front of you |
| **`N`** | Despawn All Bots |
| **`V`** | Pause / Resume Bot AI |

Singleplayer slash commands are also available: `/mcgym spawn [kit]`, `/mcgym mirror [kit]`, `/mcgym despawn`, `/mcgym pause`, `/mcgym kit <kit>`, `/mcgym savelayout [kit]`, `/mcgym stats`.

---

## Building from Source

Requires **JDK 21+** and **Gradle 9+**:

```bash
gradle build
```

The remapped Fabric JAR is output to `build/libs/mcgym-bots-1.0.5+1.21.11.jar`.

---

## Ecosystem

- [MCSim](https://github.com/NotFabii/MCSim) — Bytecode-accurate CUDA-accelerated Modern Minecraft PvP Simulator
- [MCGym-PPO](https://github.com/NotFabii/MCGym-PPO) — Pure-GPU PPO Trainer & `.mcgym` Exporter
- [MCViser](https://github.com/NotFabii/MCViser) — Live 3D WebGL Visualizer
- [MCGym-Horizon](https://github.com/NotFabii/MCGym-Horizon) — Native Rust Server Mod for Horizon

## License

MIT

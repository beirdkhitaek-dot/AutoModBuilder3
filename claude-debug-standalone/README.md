# Claude Debug Standalone – Fabric Mod

Independent of Meteor Client.

## Features
- Own ClickGUI (open with keybind)
- Responsive liquid-glass ClickGUI with readable live settings
- Keybind appears in **Minecraft Controls menu** (default: Right Shift) – fully rebindable
- Hidden glass below Y=0
- Underground players
- Player activity blocks (chests, furnaces, torches…)
- Amethyst clusters / budding
- Type-in world seed reference for scan alerts
- Underground base detection from clustered player infrastructure with a distinct overlay color
- Chat alerts for newly found base candidates and amethyst regions
- Underground grass
- Single-layer render at configurable Y
- Background scanning (less stutter)
- Chunk merging for dense detections
- New detection regions slide in as scan results appear

## How to use
1. Put the built jar in your `mods` folder (with Fabric API).
2. Launch Minecraft.
3. Go to **Options → Controls** – you will see the category **Claude Debug**.
4. The key “Open Claude Debug GUI” is bound to **Right Shift** by default. Change it to anything you want.
5. Press the key in-game to open the GUI and toggle features.

## Requirements

- Minecraft 1.21.11
- Fabric Loader and Fabric API

## Build
```bash
# On PC / Linux / WSL (recommended)
gradle build
```
The jar is `build/libs/claude-debug-standalone-1.5.0.jar`.

### Termux (experimental)
```bash
pkg install openjdk-17
# You still need a proper Gradle wrapper from a Fabric template
./gradlew build --no-daemon
```

## Logo
Claude Spark style icon, credited as requested to Chukl.

## Note
This is a clean functional base. The GUI is simple and reliable (not a full draggable multi-panel ClickGUI).
You can expand the GUI later or ask for more advanced panels.

Amethyst detection reads blocks in loaded chunks. The entered seed is included as
context in alerts; it does not predict geodes in unexplored chunks.
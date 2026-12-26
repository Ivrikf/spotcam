# Spotcam

Lock a camera anywhere in the world and watch it live in a window while you build. Made for perspective builds, which only look right from one exact spot.

Minecraft Java 26.4, Fabric. Runs on your computer only, the server needs nothing. Works with and without Sodium.

## Install
1. Fabric Loader 0.20.1 or newer and Fabric API for 26.4.
2. Put `spotcam-0.2.0.jar` in the `mods` folder.

## Use
| Key | What it does |
|---|---|
| N | Locks the camera where you stand, looking where you look |
| B | Edit: move and resize the window, aim, hide or show yourself, remove |
| V | Show or hide the window |

Aiming: drag to look, scroll to zoom, movement keys to fly. Enter saves, Esc puts the camera back.
Keys can be changed in Options > Controls. Every world and dimension remembers its own camera.

## Good to know
- The camera can only see chunks your game has loaded. Go too far away and its picture empties.
- Clouds and rain are left out of the picture.
- Without Sodium, a camera on exact whole coordinates can show a few stray light pixels between chunks.

## Develop
Needs JDK 25. Set `MOD_WORK_DIR` to keep build output out of a synced folder.

- `./gradlew build` makes the jar.
- `python art/draw_ui.py` redraws the interface sprites (see DESIGN.md).
- `./gradlew runClientGameTest [-Psodium]` plays through the mod in a real game and saves screenshots.
- `SPOTCAM_TEST=bench` with the same task measures the cost of the window.

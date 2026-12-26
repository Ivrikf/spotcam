# Spotcam

Lock a camera anywhere in your Minecraft world and watch it live in a small window while you build.

![Scattered floating strips of blocks, and a window in the corner where they line up into a heart](docs/window.png)

It is made for perspective builds, which only look right from one exact spot. From the side this is a mess of floating strips. In the window it is a heart, and it updates with every block you place.

**Minecraft Java 26.4 and 26.4.1, Fabric.** It runs only on your computer, so the server needs nothing. Works with and without Sodium.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for your game version in the `mods` folder.
3. Put `spotcam-0.3.0.jar` from the [Releases page](../../releases/latest) in the same folder.

## Use

| Key | What it does |
|---|---|
| N | Lock the camera where you stand, looking where you look |
| B | Edit the camera and its window |
| V | Show or hide the window |

You can change the keys in Options > Controls. Every world and dimension remembers its own camera.

**Edit.** Drag the window to move it. Drag a corner or scroll to resize it. You can also bring the camera to you, hide yourself from the picture, or remove the camera.

![The edit screen, with a row of colourful pixel buttons](docs/edit.png)

**Aim.** Drag to look, scroll to zoom, and use the movement keys to fly the camera. What is inside the frame is exactly what the window will show. Enter saves, Esc puts the camera back.

![The aim screen, with the picture inside viewfinder corners](docs/aim.png)

## Good to know

- The camera only sees chunks your game has loaded. If you go too far away, its picture empties.
- Clouds and rain are left out of the picture.
- Flying the camera can count as freecam. On servers with rules against that, ask first.
- Shaders and Axiom have not been tested yet.
- Without Sodium, a camera on exact whole coordinates can show a few stray light pixels between chunks.

## Made with AI

The idea, the design choices and the testing with friends are human. The code and the pixel art were written by an AI, Claude, following those choices. No code or art was copied from other mods.

## Build it yourself

You need JDK 25.

- `./gradlew build` makes the jar in `build/libs`.
- `./gradlew runClientGameTest` plays through the mod in a real game and saves screenshots. Add `-Psodium` to test with Sodium.
- `python art/draw_ui.py` redraws the interface sprites. The rules are in [DESIGN.md](DESIGN.md).

To build for 26.4.1, add `-Pminecraft_version=26.4.1 -Pfabric_api_version=0.170.1+26.4.1`. The same jar works on both versions.

## License

[MIT](LICENSE). Use it, change it and share it, just keep the license text.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

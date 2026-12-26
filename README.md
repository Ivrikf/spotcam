# <img src="src/client/resources/assets/spotcam/icon.png" width="48" align="top"> Spotcam

Lock a camera anywhere in your Minecraft world and watch it live in a small window while you build.

![Scattered floating strips of blocks, and a window in the corner where they line up into a heart](docs/window.png)

It is made for perspective builds, which only look right from one exact spot. From the side this is a mess of floating strips. In the window it is a heart, and it updates with every block you place.

**Minecraft Java 26.4 and 26.4.1, Fabric.** It runs only on your computer, so the server needs nothing. Works with and without Sodium.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for your game version in the `mods` folder.
3. Put `spotcam-0.5.0.jar` from the [Releases page](../../releases/latest) in the same folder.

## Use

| Key | What it does |
|---|---|
| N | Lock a new camera where you stand, looking where you look |
| B | Edit your cameras and their windows |
| V | Show or hide the windows |
| K | Switch to the next camera |

You can change the keys in Options > Controls. Every world and dimension remembers its own cameras, up to 6 in each.

**Edit.** Pick a camera from the row of small pictures and give it a name. Drag its window to move it. Drag a corner or scroll to resize it. The exact coordinates of a camera are written under its window. The small buttons show or hide them, change the window's shape (square, portrait, wide, circle, heart), bring the camera to you, show or hide you in the picture, and pin the window so it stays open next to other cameras. Up to 3 windows can be open at once.

![The edit screen, with a row of cameras and colourful pixel buttons](docs/edit.png)

**Photo.** Drag a PNG, JPG or WebP into the game, or choose a file, and it lies over the picture like tracing paper. Move it, resize it, turn it and set how strong it is. The mod keeps a small copy on your computer and never sends it anywhere.

![A drawing of a heart laid see-through over the blocks](docs/photo.png)

**Aim.** Drag to look, scroll to zoom, and use the movement keys to fly the camera. What is inside the frame is exactly what the window will show. Enter saves, Esc puts the camera back.

The boxes hold the camera's exact place and direction, and you can type your own numbers, like `192.11`. You can also paste three numbers at once, or the line the game copies when you press F3 + C.

![The aim screen, with the picture inside viewfinder corners](docs/aim.png)

**Share.** Copy a short code and send it to a friend who has the mod. They copy it and press the paste button, and get a camera in the same spot with the same view. The code tells where the camera is, so think before you post it on a survival server. Photos are not part of it.

## Good to know

- The camera only sees chunks your game has loaded. If you go too far away, its picture empties.
- Clouds and rain are left out of the picture.
- Flying the camera can count as freecam. On servers with rules against that, ask first.
- It runs next to Iris with shaders off. With shaders on, and with Axiom, it has not been tested yet.
- Without Sodium, a camera on exact whole coordinates can show a few stray light pixels between chunks.

## Made with AI

The idea, the design choices and the testing with friends are human. The code and the pixel art were written by an AI, Claude, following those choices. No code or art was copied from other mods.

## Build it yourself

You need JDK 25.

- `./gradlew build` makes the jar in `build/libs`.
- `./gradlew runClientGameTest` plays through the mod in a real game and saves screenshots. Add `-Psodium` to test with Sodium.
- `./gradlew runReleaseTest` does the same with the finished jar in a plain game.
- `python art/draw_ui.py` redraws the interface sprites. The rules are in [DESIGN.md](DESIGN.md).

To build for 26.4.1, add `-Pminecraft_version=26.4.1 -Pfabric_api_version=0.170.1+26.4.1`. The same jar works on both versions.

## License

[MIT](LICENSE). Use it, change it and share it, just keep the license text. The WebP reader inside the jar is [TwelveMonkeys](LICENSE-THIRD-PARTY), under its own BSD license.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

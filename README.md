# Legion Peripherals

A fork of [Tom's Peripherals](https://github.com/tom5454/Toms-Peripherals) by [tom5454](https://github.com/tom5454), an addon for [CC: Tweaked](https://modrinth.com/mod/cc-tweaked) with high resolution monitors, a GPU, keyboards and more. The fork fixes the reported bugs and adds most of the requested features, see the [changelog](CHANGELOG.md).

![A screen, a keyboard and a camera](docs/screenshot.png)

| Minecraft | Loader | CC: Tweaked | Also needed |
|---|---|---|---|
| 1.21.1 | NeoForge 21.1 | 1.115.1 or newer | |
| 26.4.1 | NeoForge 26.4.1.7-beta or newer | 1.123.0 or newer | |
| 26.4.1 | Fabric | 1.123.0 or newer | Fabric API 0.170.0 or newer, [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port) 26.4.4 or newer |
| 1.21.1 | Fabric | 1.115.1 or newer | Fabric API 0.116.0 or newer, [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port) |

## Coming from Tom's Peripherals
Remove Tom's Peripherals and add this mod, the two do not work together. Blocks and items in existing worlds are converted, make a backup first. Peripheral types (`tm_gpu`, `tm_keyboard`, ...) and events have the same names, so programs keep working. Differences you may notice:

- `getRGB` and `setRGB` of images start at 1 like all other coordinates, not at -1.
- Windows count towards the VRAM. Call `free()` on the ones you do not need, or `gpu.clearVRAM()` at the start of a program.
- Settings are in `legion_peripherals-server.toml`, the old file is not read.
- On Fabric, structure files saved with the old mod lose its blocks. Worlds are not affected.

## Blocks

### Monitors and GPU (`tm_gpu`)
Draw any graphics using Lua, even in 3D, load and save PNG files. The GPU has to touch the bottom left monitor from the side, or any monitor of the bottom or top row from below or above. A monitor block has up to 64x64 pixels, the server config allows up to 256x256.

The [wiki of the original mod](https://github.com/tom5454/Toms-Peripherals/wiki) describes the basic functions. New ones:

| Function | |
|---|---|
| `circle(x, y, radius, [color])`, `filledCircle(...)` | |
| `arc(x, y, radius, start, end, [color])` | Angles in degrees, 0 points to the right, they increase clockwise |
| `drawImage(x, y, image.ref(), [blend])` | `true` blends transparent pixels |
| `drawBuffer(x, y, width, scale, data)`, `imageFromBuffer(width, data)` | The data can be one table now |
| `gl.glEnable(0xBE2)` | Blending in 3D windows |
| `window.getParentWindow()`, `window.free()` | |
| `gpu.clearVRAM()` | Frees all images, buffers and windows |
| `gpu.setWrapCorners(true)`, `gpu.getWalls()` | One screen on several walls of a room. `getWalls` lists `{column, columns, facing}` of every wall |

`gpu.refreshSize()` waits until the size is known, no `sleep` is needed after it.

### Camera (`tm_camera`)
![Picture of a camera](docs/camera.png)

Takes pictures of the world. They are made by the server, which has no textures: blocks have the color they have on maps, and entities are boxes. It works without a player nearby, but does not load chunks.

| Function | |
|---|---|
| `takePicture(width, height, [fov])` | A list of colors, row by row. Draw it with `gpu.drawBuffer(1, 1, width, 1, picture)` |
| `setRotation(yaw, pitch)`, `getRotation()` | Degrees from the front of the block, positive values turn right and up |
| `getMaxResolution()`, `getMaxDistance()` | Limits from the server config |

### Keyboard (`tm_keyboard`)
Use your computer with a bigger monitor. Supports mouse input on Advanced Monitors and the monitors of this mod.

Press Right Control while a keyboard is open to lock the mouse. Its movement goes to the computer then, for example for first person games:

| Event | |
|---|---|
| `tm_keyboard_mouse_lock` | keyboard, locked |
| `tm_keyboard_mouse_move` | keyboard, x, y (the distance moved) |
| `tm_keyboard_mouse_click`, `tm_keyboard_mouse_up` | keyboard, button |
| `tm_keyboard_mouse_scroll` | keyboard, direction |

### Redstone Port (`tm_rsPort`)
More redstone sides for your computer.

### Watch Dog Timer (`tm_wdt`)
Restarts the computer if its internal timer reaches the end.

## Examples
[examples](examples) has programs for all of this, they fit themselves to the size of the screen.

## Building
The branch `main` is the version for Minecraft 1.21.1 and needs Java 21, the branch `26.4` is for 26.4.1 and needs Java 25.

```
cd NeoForge   # or Fabric
./gradlew build               # the mod is in build/libs
./gradlew runGameTestServer   # tests inside of Minecraft
cd ../Core && ./gradlew test  # tests of the GPU
```

## License
MIT, see [LICENSE](LICENSE). The original mod and most of the code are by tom5454, the pixel indexing fix is by [Prozacgod](https://github.com/Prozacgod).

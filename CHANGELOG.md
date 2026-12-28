# Changelog

Issue numbers are those of [Tom's Peripherals](https://github.com/tom5454/Toms-Peripherals/issues).

## 2.0.0

First release of the fork, based on Tom's Peripherals 1.3.1.

### Fixed
- `gpu.refreshSize()` returns after the size is known (#28)
- The GPU works below and above the screen (#24)
- `maxVRAMSize` is used (#45)
- `gpu.drawText` and other functions with colors like `0xFFFFFFFF` (#35)
- Images start at pixel 1, not -1 (#46, by Prozacgod in PR #43)
- The examples (#44)
- Triangles that leave a 3D window are no longer distorted, and the last column of the window is drawn
- `getConstants` of 3D windows was empty
- Rectangles, images and lines partly outside of the screen
- Keyboards placed by commands are not full of water
- The Fabric version can be started from the source code again

### Added
- Minecraft 26.4.1, worlds from 1.21.1 can be upgraded (#41)
- `circle`, `filledCircle` and `arc` (#38)
- Screens that continue around corners: `setWrapCorners`, `getWalls` (#37)
- Mouse lock for keyboards (#36)
- `clearVRAM` and `free` (#34)
- `getParentWindow` (#30)
- Camera block (#16)
- The laser pointer shows a dot on every block (#15)
- `maxMonitorResolution` in the server config, up to 256 pixels per block, which also makes smaller text possible (#13, #12)
- Transparent images in 2D and 3D (#9)
- `drawBuffer`, `imageFromBuffer` and `decodeImage` accept a table

### Changed
- The mod id is `legion_peripherals`, old worlds are converted
- Windows count towards the VRAM

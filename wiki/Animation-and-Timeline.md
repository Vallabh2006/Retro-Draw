# Animation and Timeline

## Frame Management
- **Add Blank Frame**: Inserts a new empty frame immediately after the current frame.
- **Duplicate & Advance**: Clones the current frame using copy-on-write memory sharing and moves the playhead forward.
- **Add 6 Empty Frames**: Pre-populates empty cells for sequential Paper Scan capture.
- **Hold Frames**: Tap a frame's badge (`1`, `1 (×2)`, etc.) to cycle how many frames it holds (animating on 1s, 2s, 3s, 4s).
- **Delete Frame**: Removes the current frame with full Undo support (minimum 1 frame is always preserved).

## Onion Skinning & FPS
- Toggle **Onion Skin** to ghost previous frames (red) and next frames (green).
- Tap the **FPS** badge to set any frame rate from **1 to 120 FPS**, choosing between **Keep Frames** (changes total duration) or **Keep Duration** (scales hold frames).
- Cycle playback speed (`0.25x`, `0.5x`, `1x`, `2x`), playback mode (`Loop`, `Ping-Pong`, `Once`, `Reverse`), and time display (`Frames`, `Sec+Frames`, `Timecode`).

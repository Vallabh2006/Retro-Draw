# Retro Draw

**Retro Draw** is an offline 2D drawing and frame-by-frame animation studio for Android built in **Kotlin** and **Jetpack Compose**.

## Key Features

- **Drawing Engine**: Round, Pixel, Chisel, Airbrush, and Charcoal brushes with size, opacity, hardness, stylus pressure, palm rejection, and adjustable stroke stabilizer (20% default).
- **Precision Shapes & Ruler**: Line, Dotted Line, Circle, Ellipse, 2-Focus Ellipse, Rectangle, Triangle, Diamond, Pentagon, Hexagon, Arrow, and Star, plus a movable/rotatable **Ruler** for parallel straight strokes.
- **Colour & Palette**: Interactive HSV colour wheel, Hue/Saturation/Brightness sliders, HEX input, primary/secondary swap, **Palette History**, and **hold-to-pick** live eyedropper on the canvas.
- **Fill & Erase**: Scanline Flood Fill and **Reverse Bucket** (`Erase Fill`) with adjustable tolerance and all-layers boundary sampling.
- **Layers & Snappy Resize**: Multi-layer stack with visibility, lock, alpha lock, opacity, merge down, and non-destructive **Resize / Move Layer** with snapping to canvas middle, edges, and other visible layers.
- **Frame-by-Frame Animation**: Horizontal (portrait) and side-strip (landscape) timeline with live frame thumbnails, `0.6s` hold-bounce drag-to-rearrange, adjacent multi-frame selection, bulk duplicate/delete, color-coded past 3 onion-skin layers, and `1–120` FPS playback.
- **Paper Scan & Video/Image Import**: On-device CameraX paper-to-line-art scanner (Clean Ink, Soft Pencil, Colour, Raw Photo) with shadow removal and previous-frame ghost overlay, plus Image and Video frame import with preview.
- **Projects, Timelapse & Export**: Projects gallery with Open, Duplicate, Rename, and Delete; automatic saving after every change; step-by-step **Drawing Timelapse** player; and export to **PNG**, **JPG**, **WebP**, **Animated GIF**, **MP4 (H.264)**, and `.rdraw` project bundles with live pre-export preview.

## Module Structure

- `core-model` — Domain models, tool enums, project and scan configurations
- `core-drawing` — Copy-on-write bitmap store (`CowBitmapStore`), stroke smoother, brush/shape/fill rendering
- `core-layers` — Layer compositor, layer manager, and `SnapEngine`
- `core-animation` — Timeline operations, frame group reordering, onion skinning, playback stepping
- `core-scan` — On-device perspective warp, illumination normalization, and line extraction
- `core-export` — Still/GIF/MP4 exporters, `VideoImporter`, and `.rdraw` ZIP project storage
- `app` — Jetpack Compose UI, adaptive portrait/landscape/tablet studio, CameraX integration

## Documentation

See [wiki/Home.md](wiki/Home.md) for detailed user guides:
- [Drawing and Layers](wiki/Drawing-and-Layers.md)
- [Paper Scan Guide](wiki/Paper-Scan-Guide.md)
- [Animation and Timeline](wiki/Animation-and-Timeline.md)
- [Export and Projects](wiki/Export-and-Projects.md)

## Build & Test

- **Minimum Android**: API 26 (Android 8.0)
- **Target / Compile SDK**: API 34

```bash
./gradlew :core-model:test :core-drawing:testDebugUnitTest :core-layers:testDebugUnitTest :core-animation:testDebugUnitTest :core-export:testDebugUnitTest :app:assembleDebug
```

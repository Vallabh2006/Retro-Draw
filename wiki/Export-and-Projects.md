# Export and Projects

## Export Formats
- **PNG / JPEG / WebP**: Exports the current frame. PNG and WebP support transparent backgrounds.
- **GIF**: Encodes an animated GIF89a with per-frame hold delays and optional transparency.
- **MP4**: Encodes an H.264 MP4 video using hardware-accelerated `MediaCodec` and `MediaMuxer`.
- **RDRAW**: Exports the full editable project bundle.

Once an export finishes, use **Share** to send the file to another app.

## Project Management & Autosave
- Retro Draw automatically saves a recovery snapshot every 15 seconds to `autosave.rdraw` using atomic file writes.
- Use **Projects** to create a new canvas (`720p`, `1080p`, `Square`, `9:16`, or `Retro 320×240`) or reopen saved `.rdraw` files.

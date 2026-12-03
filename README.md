# Aetherium HoloMedia

Paper plugin for AETHERIUM's server-authoritative floating media displays.

## Compatibility
- Minecraft / Paper 1.21.4
- Java 21
- Optional companion: [Aetherium HoloMedia Client](https://github.com/alcusero2003/Aetherium-HoloMedia-Client)
- GUI integration: existing AetheriumGUIBridge repository

## Current implementation
- Persistent display anchors using invisible Bukkit TextDisplay entities.
- Server-to-client display snapshots on the `aetherium:holomedia_sync` plugin channel.
- HTTPS source validation and supported YouTube host allowlist.
- Per-display width, height, world position, vertical offset, yaw, pitch and camera-facing mode.
- Guided creation, editing, positioning, orientation and height wizards.
- Build JARs are published as GitHub Release assets to avoid relying on Actions artifact storage.

## Commands
- `/holomedia help` or `/hm help`
- `/hm panel` — open the AetheriumGUIBridge HoloMedia panel
- `/hm status` — show registry status
- `/hm wizard create` — create a display and set its source
- `/hm wizard edit` — change an existing display's source/type
- `/hm wizard size` — set width and height (0.25–16 blocks)
- `/hm wizard position` — set the display's world and center position
- `/hm wizard orientation` — set yaw and pitch; switches off camera-facing mode
- `/hm wizard height` — apply a vertical offset (-16 to 16 blocks)
- `/hm create <id>` — create an empty display at your position
- `/hm set <id> <image|video|youtube|audio> <https-url>` — set a source
- `/hm size <id> <width> <height>`
- `/hm remove <id>`
- `/hm list`
- `/hm reload`

Administration requires `holomedia.admin`. IDs may contain letters, numbers, underscores and hyphens (up to 32 characters).

## Client compatibility and media status
- Paper owns permissions, display definitions and placement.
- The optional Fabric companion currently downloads and renders static PNG/JPEG images in world space.
- Vanilla clients do not render arbitrary remote images or video; they can only use capabilities available to the server/client vanilla UI.
- GIF animation, video playback, audio playback and in-world YouTube embedding are not claimed as implemented yet.
- YouTube URLs are references only until a compliant official embedded-player integration is available. Never download/extract YouTube streams or bypass ads/player restrictions.

## Download
Use the latest successful GitHub Release asset:
https://github.com/alcusero2003/Aetherium-HoloMedia/releases

## Build
Run `gradle clean build` with Java 21. GitHub Actions publishes the Paper JAR as a Release asset after successful pushes to `main`.

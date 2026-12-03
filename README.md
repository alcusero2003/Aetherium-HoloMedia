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
- `/hm transition status|on|off` — inspect or toggle automatic transitions
- `/hm transition teleports <on|off>` — toggle portal, TPA and long-distance teleport overlays
- `/hm transition world-change <on|off>` — toggle dimension/world transition overlays
- `/hm transition join <on|off>` — toggle the welcome transition after a player joins
- `/hm transition <message>` — broadcast a transition announcement to Fabric clients
- `/hm library list` — list Architect-owned media assets
- `/hm library url <id> <https-url>` — associate a public direct file URL with a registered asset
- `/hm setasset <display> <asset>` — assign a library asset to a hologram and sync it to compatible clients
- `/hm library add <id> <audio|image|gif|video> <filename>` — register a file already copied into the matching server media folder
- `/hm prize <id> <disc|painting>` — issue an official collectible to yourself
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
- The Fabric companion supports PNG/JPEG, animated GIF and direct MP4 video (video-only; MP4 audio is not decoded). YouTube and standalone audio use the external-player fallback. Synchronized in-world audio/video playback and a shared server media download service are not implemented yet.
- YouTube links open through the official YouTube URL in the player's browser; no stream extraction, downloading, ad bypass or embed restriction circumvention is performed.
- The server media library stores Architect-owned files under `plugins/AetheriumHoloMedia/media/` in `audio`, `images`, `gifs` and `videos`. Copy a file into the matching folder, then register it with `/hm library add`. The original file remains server-owned, while a separate public direct HTTPS URL is used by compatible clients to fetch it. Clients still download directly from that public host; the plugin does not yet act as a media proxy or distribute file bytes.
- Official prize items carry persistent metadata and a unique serial value, but global serial tracking, anti-duplication enforcement and player-to-player trading validation still need implementation.
- Transition overlays are sent per player after joining (40 ticks after join), teleporting or changing worlds, and can be manually broadcast. Their percentage is visual animation, not actual chunk-loading progress; the overlay renders after the Fabric HUD is available and does not replace the earliest vanilla loading screen.

## Download
Use the latest successful GitHub Release asset:
https://github.com/alcusero2003/Aetherium-HoloMedia/releases

## Build
Run `gradle clean build` with Java 21. GitHub Actions publishes the Paper JAR as a Release asset after successful pushes to `main`.

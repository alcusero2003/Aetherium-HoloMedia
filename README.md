# Aetherium HoloMedia

Paper plugin for AETHERIUM's server-authoritative floating media displays.

## Compatibility
- Minecraft / Paper 1.21.4
- Java 21
- Optional companion: [Aetherium HoloMedia Client](https://github.com/alcusero2003/Aetherium-HoloMedia-Client)
- GUI integration: existing AetheriumGUIBridge repository

## Current implementation
- Persistent display anchors using invisible Bukkit TextDisplay entities.
- Server-to-client display snapshots on `aetherium:holomedia_sync` and bounded asset transfer on `aetherium:holomedia_transfer`.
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
- `/hm setasset <display> <asset>` — assign a server-library image, GIF or MP4 to a hologram; compatible Fabric clients request the file directly from the server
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
- `/hm set <id> <image|video|youtube|audio|external> <https-url>` — set a server-independent HTTPS source
- `/hm size <id> <width> <height>`
- `/hm remove <id>`
- `/hm list`
- `/hm reload`

Administration requires `holomedia.admin`. IDs may contain letters, numbers, underscores and hyphens (up to 32 characters).

## Client compatibility and media status
- Paper owns permissions, display definitions and placement.
- The optional Fabric companion currently downloads and renders static PNG/JPEG images in world space.
- Vanilla clients do not render arbitrary remote images or video; they can only use capabilities available to the server/client vanilla UI.
- The Fabric companion supports PNG/JPEG, animated GIF, direct MP4 video (video-only; MP4 audio is not decoded), and server-library MP3/WAV audio holograms with proximity attenuation and a shared server playback offset. YouTube and standalone audio use the external-player fallback. Server-library images, GIFs, MP4s and audio can be transferred in bounded chunks and SHA-256 verified before decoding. Audio holograms and official music discs use a shared server timeline; playback pauses outside 40 blocks or in another dimension and resumes at the current timeline position when the player returns.
- External sources do not have to be stored on the Minecraft server or on the Architect's computer. Use `youtube` for official YouTube links, `external` for a page on another HTTPS provider (for example Vimeo, Twitch, SoundCloud or Spotify), `audio` for a direct HTTPS audio file, and `video` for a direct MP4 or a provider page. Press `O` while looking at the panel to open its HTTPS source in the player's default browser/player. YouTube and provider pages are opened through their official site; no stream extraction, downloading, ad bypass or embed restriction circumvention is performed. Direct external PNG/JPEG/GIF/MP4 files are fetched by each compatible client into its own local cache, not copied to the server. Provider pages themselves are not downloaded. External audio URLs and provider-page playback occur outside Minecraft. Server-library audio assets can be assigned to `audio` holograms with `/hm setasset`; compatible Fabric clients download the file over the existing verified transfer channel and play it in-world. Vanilla clients do not render custom audio holograms.
- The server media library stores Architect-owned files under `plugins/AetheriumHoloMedia/media/` in `audio`, `images`, `gifs` and `videos`. Copy a file into the matching folder, then register it with `/hm library add`. `/hm setasset` uses the server's own plugin-message transfer channel for images, GIFs and MP4s; no public URL or additional HTTP port is required for those assets. `/hm library url` remains available for external HTTPS sources used by direct-URL workflows. Audio assets can be registered and issued as collectible discs with `/hm prize <asset> disc`. Right-click an official disc to start its shared, spatial playback at your location; right-click the same disc again to stop it. The server broadcasts the same start timestamp to connected players, and sends the active playback state to players who join later. Compatible Fabric clients download the audio through the verified transfer channel. Discs retain their server-issued asset ID and unique serial so they can be traded without losing their identity.
- Official prize items carry persistent metadata and a unique serial value, but global serial tracking, anti-duplication enforcement and player-to-player trading validation still need implementation.
- Transition overlays are sent per player after joining (40 ticks after join), teleporting or changing worlds, and can be manually broadcast. Hologram snapshots are also refreshed after a successful teleport and when a world loads, so clients resolve the correct dimension keys. The transition percentage is visual animation, not actual chunk-loading progress; the overlay renders after the Fabric HUD is available and does not replace the earliest vanilla loading screen.

## Download
Use the latest successful GitHub Release asset:
https://github.com/alcusero2003/Aetherium-HoloMedia/releases

## Build
Run `gradle clean build` with Java 21. GitHub Actions publishes the Paper JAR as a Release asset after successful pushes to `main`.

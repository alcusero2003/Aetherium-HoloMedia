# Aetherium HoloMedia

Multimedia hologram and display system for AETHERIUM on Paper 1.21.4 / Java 21.

## Scope

- Floating text holograms with formatting, animation and interaction.
- Image and animated-image displays, subject to supported formats and resource limits.
- Configurable 2D/3D display surfaces placed in the Minecraft world.
- Server-authoritative placement, permissions, schedules and playback state.
- Integration point for the existing AetheriumGUIBridge and Architect Control Center.
- Optional client companion for advanced multimedia rendering.

## Media sources

- Local/server-hosted media and HTTPS media URLs.
- YouTube links are accepted as source references, but in-world playback must use a compliant official embedded-player integration. The implementation must not download, extract, proxy, or strip audio/video from YouTube.
- If an official in-game embed cannot be implemented reliably or within YouTube's terms, provide a safe open-in-browser fallback and clearly indicate that limitation.

## Compatibility

- Minecraft server: Paper 1.21.4
- Java: 21
- Client companion: optional Fabric mod; vanilla clients retain supported text/basic hologram functionality.

## Planned commands

- `/holomedia` — help and status
- `/holomedia create <id>`
- `/holomedia edit <id>`
- `/holomedia remove <id>`
- `/holomedia reload`

Exact command permissions and syntax will be finalized during implementation.

## Design principles

1. Paper remains authoritative for permissions, locations and synchronization.
2. Media playback must be opt-in and resource-bounded.
3. Cache media safely; validate HTTPS sources and file types.
4. Never force-download large media to clients without consent.
5. Keep the plugin independent from the client mod and connect through a versioned protocol.
6. Do not modify Genesis 1 or Genesis 2.

## Status

Repository initialized. Implementation, protocol design, dependency selection and build verification are pending.

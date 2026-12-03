package com.aetherium.holomedia;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class HoloMediaPlugin extends JavaPlugin implements Listener {
    public static final String ANCHOR_TAG = "aetherium_holomedia_anchor";
    public static final String SYNC_CHANNEL = "aetherium:holomedia_sync";
    public static final String TRANSFER_CHANNEL = "aetherium:holomedia_transfer";
    public static final String TRANSITION_CHANNEL = "aetherium:holomedia_transition";
    public static final String AUDIO_CHANNEL = "aetherium:holomedia_audio";
    private record ActiveDisc(String eventId, String assetId, String world, double x, double y, double z, long startedAt) {}
    private final Map<String, ActiveDisc> activeDiscs = new ConcurrentHashMap<>();
    private MediaLibrary mediaLibrary;
    private MediaTransferService mediaTransferService;
    public MediaLibrary mediaLibrary() { return mediaLibrary; }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        mediaLibrary = new MediaLibrary(this);
        mediaTransferService = new MediaTransferService(this);
        var command = getCommand("holomedia");
        if (command == null) {
            getLogger().severe("Command 'holomedia' is missing from plugin.yml; disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        HoloMediaCommand executor = new HoloMediaCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(new HoloMediaTabCompleter(this));
        getServer().getPluginManager().registerEvents(executor, this);
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, SYNC_CHANNEL);
        getServer().getMessenger().registerIncomingPluginChannel(this, TRANSFER_CHANNEL, mediaTransferService);
        getServer().getMessenger().registerOutgoingPluginChannel(this, TRANSFER_CHANNEL);
        getServer().getMessenger().registerOutgoingPluginChannel(this, TRANSITION_CHANNEL);
        getServer().getMessenger().registerOutgoingPluginChannel(this, AUDIO_CHANNEL);
        getConfig().addDefault("transitions.enabled", true);
        getConfig().addDefault("transitions.teleports", true);
        getConfig().addDefault("transitions.world-change", true);
        getConfig().addDefault("transitions.join", true);
        getConfig().options().copyDefaults(true);
        saveConfig();
        Bukkit.getScheduler().runTask(this, this::restoreLoadedAnchors);
        var displays = getConfig().getConfigurationSection("displays");
        int count = displays == null ? 0 : displays.getKeys(false).size();
        getLogger().info("Aetherium HoloMedia enabled. Display registry loaded: " + count);
    }

    @Override
    public void onDisable() {
        getServer().getMessenger().unregisterIncomingPluginChannel(this, TRANSFER_CHANNEL, mediaTransferService);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, TRANSFER_CHANNEL);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, SYNC_CHANNEL);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, TRANSITION_CHANNEL);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, AUDIO_CHANNEL);
        if (mediaTransferService != null) mediaTransferService.close();
    }

    public void reloadSettings() { reloadConfig(); restoreLoadedAnchors(); syncAllPlayers(); }

    private void restoreLoadedAnchors() {
        var section = getConfig().getConfigurationSection("displays");
        if (section == null) return;
        for (String id : section.getKeys(false)) ensureAnchor(id);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (!player.isOnline()) return;
            sendSnapshot(player);
            activeDiscs.values().forEach(audio -> sendAudioStart(player, audio));
            if (getConfig().getBoolean("transitions.enabled", true)
                    && getConfig().getBoolean("transitions.join", true)) {
                sendTransition(player, "BIENVENIDO A AETHERIUM");
            }
        }, 40L);
    }

    public void syncAllPlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) sendSnapshot(player);
    }

    @EventHandler
    public void onOfficialDiscUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        var item = event.getItem();
        String assetId = mediaLibrary.getOfficialAssetId(item);
        String serial = mediaLibrary.getOfficialSerial(item);
        if (assetId == null || serial == null) return;
        MediaLibrary.Asset asset = mediaLibrary.get(assetId);
        if (asset == null || !"audio".equals(asset.type())) return;

        ActiveDisc active = activeDiscs.remove(serial);
        if (active != null) {
            sendAudioStop(active.eventId());
            event.getPlayer().sendMessage(org.bukkit.ChatColor.GRAY + "[AETHERIUM] Disco detenido.");
            return;
        }

        var location = event.getPlayer().getLocation();
        ActiveDisc created = new ActiveDisc(serial, assetId, location.getWorld().getKey().toString(),
                location.getX(), location.getY(), location.getZ(), System.currentTimeMillis());
        activeDiscs.put(serial, created);
        sendAudioStart(created);
        event.getPlayer().sendMessage(org.bukkit.ChatColor.LIGHT_PURPLE + "[AETHERIUM] " + asset.title() + " está sonando cerca de ti.");
    }

    private String audioStartJson(ActiveDisc audio) {
        return """
                {"action":"start","eventId":"%s","assetId":"%s","world":"%s","x":%s,"y":%s,"z":%s,"startedAt":%s}
                """.formatted(escapeJson(audio.eventId()), escapeJson(audio.assetId()), escapeJson(audio.world()),
                audio.x(), audio.y(), audio.z(), audio.startedAt());
    }

    private void sendAudioStart(ActiveDisc audio) {
        sendAudioPacket(audioStartJson(audio));
    }

    private void sendAudioStart(Player player, ActiveDisc audio) {
        sendAudioPacket(player, audioStartJson(audio));
    }

    private void sendAudioStop(String eventId) {
        String json = """
                {"action":"stop","eventId":"%s"}
                """.formatted(escapeJson(eventId));
        sendAudioPacket(json);
    }

    private void sendAudioPacket(String json) {
        byte[] packet = encodeAudioPacket(json);
        if (packet == null) return;
        for (Player player : Bukkit.getOnlinePlayers()) player.sendPluginMessage(this, AUDIO_CHANNEL, packet);
    }

    private void sendAudioPacket(Player player, String json) {
        byte[] packet = encodeAudioPacket(json);
        if (packet != null && player.isOnline()) player.sendPluginMessage(this, AUDIO_CHANNEL, packet);
    }

    private byte[] encodeAudioPacket(String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        if (body.length > 8192) return null;
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            writeVarInt(out, body.length);
            out.write(body);
            return bytes.toByteArray();
        } catch (IOException ex) {
            getLogger().warning("Could not encode HoloMedia audio event: " + ex.getMessage());
            return null;
        }
    }

    /** Sends a transition caption only to the player who is travelling. */
    public void sendTransition(Player player, String message) {
        if (player == null || !player.isOnline()) return;
        String safe = message == null ? "ATRAVESANDO EL VELO" : message.strip();
        if (safe.isEmpty()) safe = "ATRAVESANDO EL VELO";
        if (safe.length() > 120) safe = safe.substring(0, 120);
        byte[] body = safe.getBytes(StandardCharsets.UTF_8);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            writeVarInt(out, body.length);
            out.write(body);
            player.sendPluginMessage(this, TRANSITION_CHANNEL, bytes.toByteArray());
        } catch (IOException ex) {
            getLogger().warning("Could not send HoloMedia transition: " + ex.getMessage());
        }
    }

    /** Broadcast is reserved for Architect announcements, not individual travel. */
    public void broadcastTransition(String message) {
        for (Player player : Bukkit.getOnlinePlayers()) sendTransition(player, message);
    }

    @EventHandler
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (!getConfig().getBoolean("transitions.enabled", true)
                || !getConfig().getBoolean("transitions.teleports", true)) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;
        boolean worldChange = !from.getWorld().equals(to.getWorld());
        boolean showWorldChange = worldChange && getConfig().getBoolean("transitions.world-change", true);
        double distanceSquared = worldChange ? Double.MAX_VALUE : from.distanceSquared(to);
        boolean portal = switch (event.getCause()) {
            case NETHER_PORTAL, END_PORTAL, END_GATEWAY -> true;
            default -> false;
        };
        boolean pluginTeleport = event.getCause() == PlayerTeleportEvent.TeleportCause.PLUGIN;
        boolean showTeleport = getConfig().getBoolean("transitions.teleports", true)
                && (portal || pluginTeleport || (!worldChange && distanceSquared >= 24.0 * 24.0));
        if (!showWorldChange && !showTeleport) return;
        String caption = showWorldChange ? "ABRIENDO CAMINO A OTRO MUNDO"
                : portal ? "ATRAVESANDO EL PORTAL" : "TRASPASANDO EL VELO";
        Player traveller = event.getPlayer();
        Location destination = to.clone();
        // PlayerTeleportEvent fires before the move is committed. Verify arrival on the next tick
        // so cancelled teleports never trigger a transition on the client.
        Bukkit.getScheduler().runTask(this, () -> {
            if (!traveller.isOnline() || destination.getWorld() == null) return;
            Location arrived = traveller.getLocation();
            if (arrived.getWorld() == null || !arrived.getWorld().equals(destination.getWorld())) return;
            if (arrived.distanceSquared(destination) > 16.0) return;
            sendTransition(traveller, caption);
        });
    }



    public void sendSnapshot(Player player) {
        var section = getConfig().getConfigurationSection("displays");
        StringBuilder json = new StringBuilder("[");
        if (section != null) {
            boolean first = true;
            for (String id : section.getKeys(false)) {
                String base = "displays." + id;
                String world = getConfig().getString(base + ".world", "");
                World bukkitWorld = Bukkit.getWorld(world);
                String dimensionKey = bukkitWorld == null ? world : bukkitWorld.getKey().toString();
                String type = getConfig().getString(base + ".type", "unset");
                String source = getConfig().getString(base + ".source", "");
                if (world.isBlank() || !type.matches("image|video|youtube|audio|external")) continue;
                if (!first) json.append(',');
                first = false;
                json.append("{\"id\":\"").append(escapeJson(id)).append("\",")
                    .append("\"world\":\"").append(escapeJson(dimensionKey)).append("\",")
                    .append("\"x\":").append(getConfig().getDouble(base + ".x")).append(',')
                    .append("\"y\":").append(getConfig().getDouble(base + ".y")).append(',')
                    .append("\"z\":").append(getConfig().getDouble(base + ".z")).append(',')
                    .append("\"width\":").append(getConfig().getDouble(base + ".width", 3.0)).append(',')
                    .append("\"height\":").append(getConfig().getDouble(base + ".height", 2.0)).append(',')
                    .append("\"yOffset\":").append(getConfig().getDouble(base + ".y-offset", 0.0)).append(',')
                    .append("\"yaw\":").append(getConfig().getDouble(base + ".yaw", 0.0)).append(',')
                    .append("\"pitch\":").append(getConfig().getDouble(base + ".pitch", 0.0)).append(',')
                    .append("\"billboard\":").append(getConfig().getBoolean(base + ".billboard", true)).append(',')
                    .append("\"type\":\"").append(escapeJson(type)).append("\",")
                    .append("\"source\":\"").append(escapeJson(source)).append("\",")
                    .append("\"audioElapsedMs\":").append(type.equals("audio")
                            && getConfig().getLong(base + ".audio-start-ms", 0L) > 0L
                            ? Math.max(0L, System.currentTimeMillis() - getConfig().getLong(base + ".audio-start-ms")) : 0L)
                    .append('}');
            }
        }
        json.append(']');
        byte[] body = json.toString().getBytes(StandardCharsets.UTF_8);
        if (body.length > 30000) {
            getLogger().warning("HoloMedia snapshot too large; not sent to " + player.getName());
            return;
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            writeVarInt(out, body.length);
            out.write(body);
            player.sendPluginMessage(this, SYNC_CHANNEL, bytes.toByteArray());
        } catch (IOException ex) {
            getLogger().warning("Could not send HoloMedia snapshot: " + ex.getMessage());
        }
    }

    private static void writeVarInt(DataOutputStream out, int value) throws IOException {
        while ((value & -128) != 0) {
            out.writeByte(value & 127 | 128);
            value >>>= 7;
        }
        out.writeByte(value);
    }

    private static String escapeJson(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                case '\n' -> result.append("\\n");
                case '\r' -> result.append("\\r");
                case '\t' -> result.append("\\t");
                default -> { if (ch < 32) result.append(String.format("\\u%04x", (int) ch)); else result.append(ch); }
            }
        }
        return result.toString();
    }

    /**
     * Refreshes each online client's dimension-key mapping after a teleport.
     * This is deliberately independent of the optional transition-overlay setting.
     */
    @EventHandler
    public void onPlayerTeleportSync(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        Location destination = event.getTo();
        if (destination == null) return;
        Bukkit.getScheduler().runTask(this, () -> {
            if (!player.isOnline()) return;
            Location arrived = player.getLocation();
            if (arrived.getWorld() == null || destination.getWorld() == null
                    || !arrived.getWorld().equals(destination.getWorld())
                    || arrived.distanceSquared(destination) > 16.0) return;
            sendSnapshot(player);
        });
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        var section = getConfig().getConfigurationSection("displays");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                if (event.getWorld().getName().equals(getConfig().getString("displays." + id + ".world"))) ensureAnchor(id);
            }
        }
        // Re-resolve Bukkit world names to canonical Minecraft dimension keys for clients already online.
        Bukkit.getScheduler().runTask(this, this::syncAllPlayers);
    }

    public void ensureAnchor(String id) {
        String path = "displays." + id;
        String worldName = getConfig().getString(path + ".world");
        World world = worldName == null ? null : Bukkit.getWorld(worldName);
        if (world == null) return;
        Location location = new Location(world, getConfig().getDouble(path + ".x"),
                getConfig().getDouble(path + ".y"), getConfig().getDouble(path + ".z"));
        Entity existing = null;
        String rawUuid = getConfig().getString(path + ".anchor-uuid", "");
        try { if (!rawUuid.isBlank()) existing = Bukkit.getEntity(UUID.fromString(rawUuid)); }
        catch (IllegalArgumentException ignored) { }
        if (existing instanceof TextDisplay display && display.isValid()) {
            if (!display.getWorld().equals(world) || display.getLocation().distanceSquared(location) > 0.0001) display.teleport(location);
            configureAnchor(display, id);
            return;
        }
        TextDisplay display = (TextDisplay) world.spawnEntity(location, EntityType.TEXT_DISPLAY);
        configureAnchor(display, id);
        getConfig().set(path + ".anchor-uuid", display.getUniqueId().toString());
        saveConfig();
    }

    private void configureAnchor(TextDisplay display, String id) {
        display.addScoreboardTag(ANCHOR_TAG);
        display.addScoreboardTag("aetherium_holomedia_id_" + id);
        display.setText("");
        display.setPersistent(true);
        display.setShadowed(false);
        display.setSeeThrough(true);
        display.setDefaultBackground(false);
    }

    public void removeAnchor(String id) {
        String rawUuid = getConfig().getString("displays." + id + ".anchor-uuid", "");
        try {
            if (!rawUuid.isBlank()) {
                Entity entity = Bukkit.getEntity(UUID.fromString(rawUuid));
                if (entity != null) entity.remove();
            }
        } catch (IllegalArgumentException ignored) { }
    }
}

package com.aetherium.holomedia;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * Server-authoritative media delivery over the existing Minecraft plugin channel.
 * The client requests a catalogue ID; filesystem paths are never exposed.
 */
public final class MediaTransferService implements PluginMessageListener, AutoCloseable {
    public static final String CHANNEL = HoloMediaPlugin.TRANSFER_CHANNEL;
    private static final int CHUNK_BYTES = 24 * 1024;
    private static final int MAX_ID_BYTES = 64;
    private static final long REQUEST_COOLDOWN_MS = 3000L;
    private static final long SEND_TIMEOUT_SECONDS = 15L;
    private final HoloMediaPlugin plugin;
    private final Map<UUID, Long> lastRequest = new ConcurrentHashMap<>();
    private final Set<UUID> activeTransfers = ConcurrentHashMap.newKeySet();

    public MediaTransferService(HoloMediaPlugin plugin) { this.plugin = plugin; }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!CHANNEL.equals(channel) || message == null || message.length > 128 || !player.isOnline()) return;
        String id;
        try {
            int[] cursor = {0};
            int length = readVarInt(message, cursor);
            if (length < 1 || length > MAX_ID_BYTES || cursor[0] + length != message.length) return;
            id = new String(message, cursor[0], length, StandardCharsets.UTF_8);
        } catch (RuntimeException ex) { return; }
        if (!id.matches("[A-Za-z0-9_-]{1,40}")) return;

        long now = System.currentTimeMillis();
        Long previous = lastRequest.put(player.getUniqueId(), now);
        if (previous != null && now - previous < REQUEST_COOLDOWN_MS) return;
        if (!activeTransfers.add(player.getUniqueId())) return;

        MediaLibrary.Asset asset = plugin.mediaLibrary().get(id);
        if (asset == null) { activeTransfers.remove(player.getUniqueId()); return; }
        Path root = plugin.mediaLibrary().getRoot().toAbsolutePath().normalize();
        Path file = root.resolve(folder(asset.type())).resolve(asset.file()).normalize();
        long limit = limit(asset.type());
        if (!file.startsWith(root) || Files.isSymbolicLink(file) || Files.isSymbolicLink(file.getParent())
                || !Files.isRegularFile(file)) {
            activeTransfers.remove(player.getUniqueId());
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> transfer(player, asset, file, limit));
    }

    private void transfer(Player player, MediaLibrary.Asset asset, Path file, long limit) {
        try {
            long size = Files.size(file);
            if (size <= 0 || size > limit) throw new IOException("Asset exceeds its delivery limit");
            int total = (int) ((size + CHUNK_BYTES - 1) / CHUNK_BYTES);
            String digest;
            try (InputStream in = Files.newInputStream(file)) {
                MessageDigest sha = MessageDigest.getInstance("SHA-256");
                byte[] buffer = new byte[CHUNK_BYTES];
                int n;
                while ((n = in.read(buffer)) != -1) sha.update(buffer, 0, n);
                digest = HexFormat.of().formatHex(sha.digest());
            }

            // Read off-thread, but send one packet at a time on the server thread.
            // This bounds queued packet memory instead of scheduling thousands of tasks.
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buffer = new byte[CHUNK_BYTES];
                for (int index = 0; index < total; index++) {
                    if (!player.isOnline() || !plugin.isEnabled()) throw new IOException("Player disconnected or plugin disabled");
                    int expected = (int) Math.min(CHUNK_BYTES, size - (long) index * CHUNK_BYTES);
                    int offset = 0;
                    while (offset < expected) {
                        int n = in.read(buffer, offset, expected - offset);
                        if (n < 0) throw new IOException("Unexpected end of media file");
                        offset += n;
                    }
                    byte[] packet = encodeChunk(asset.id(), digest, index, total, size,
                            java.util.Arrays.copyOf(buffer, expected));
                    sendOnServerThread(player, packet);
                }
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("Media transfer failed for " + asset.id() + ": " + ex.getMessage());
        } finally {
            activeTransfers.remove(player.getUniqueId());
        }
    }

    private void sendOnServerThread(Player player, byte[] packet) throws Exception {
        if (Bukkit.isPrimaryThread()) {
            if (!player.isOnline()) throw new IOException("Player disconnected");
            player.sendPluginMessage(plugin, CHANNEL, packet);
            return;
        }
        CompletableFuture<Void> sent = new CompletableFuture<>();
        Bukkit.getScheduler().runTask(plugin, () -> {
            try {
                if (!plugin.isEnabled() || !player.isOnline()) throw new IOException("Player disconnected");
                player.sendPluginMessage(plugin, CHANNEL, packet);
                sent.complete(null);
            } catch (Throwable ex) {
                sent.completeExceptionally(ex);
            }
        });
        sent.get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    private static byte[] encodeChunk(String id, String hash, int index, int total, long size, byte[] data) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(data.length + 128);
        DataOutputStream out = new DataOutputStream(bytes);
        // Must match MediaChunkPayload.CODEC exactly: id, hash, index, total, size, byte array.
        writeString(out, id);
        writeString(out, hash);
        writeVarInt(out, index);
        writeVarInt(out, total);
        out.writeLong(size);
        writeVarInt(out, data.length);
        out.write(data);
        return bytes.toByteArray();
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] data = value.getBytes(StandardCharsets.UTF_8);
        writeVarInt(out, data.length);
        out.write(data);
    }
    private static void writeVarInt(DataOutputStream out, int value) throws IOException {
        while ((value & -128) != 0) { out.writeByte(value & 127 | 128); value >>>= 7; }
        out.writeByte(value);
    }
    private static int readVarInt(byte[] data, int[] cursor) {
        int result = 0, shift = 0;
        while (shift < 35) {
            if (cursor[0] >= data.length) throw new IllegalArgumentException();
            int b = data[cursor[0]++] & 255;
            result |= (b & 127) << shift;
            if ((b & 128) == 0) return result;
            shift += 7;
        }
        throw new IllegalArgumentException();
    }
    private static String folder(String type) {
        return switch (type) { case "audio" -> "audio"; case "image" -> "images"; case "gif" -> "gifs"; default -> "videos"; };
    }
    private static long limit(String type) {
        return switch (type) {
            case "video" -> 128L * 1024 * 1024;
            case "audio" -> 32L * 1024 * 1024;
            default -> 12L * 1024 * 1024;
        };
    }
    @Override public void close() { lastRequest.clear(); activeTransfers.clear(); }
}

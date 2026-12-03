package com.aetherium.holomedia;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** Server-owned media catalogue and authenticated collectible item factory. */
public final class MediaLibrary {
    public record Asset(String id, String type, String file, String title, String publicUrl) {}
    private final HoloMediaPlugin plugin;
    private final Path root;
    private final YamlConfiguration catalogue = new YamlConfiguration();
    private final NamespacedKey assetKey;
    private final NamespacedKey serialKey;
    private final NamespacedKey ownerKey;
    private final Map<String, Asset> assets = new LinkedHashMap<>();

    public MediaLibrary(HoloMediaPlugin plugin) {
        this.plugin = plugin;
        this.root = plugin.getDataFolder().toPath().resolve("media");
        this.assetKey = new NamespacedKey(plugin, "media_asset");
        this.serialKey = new NamespacedKey(plugin, "media_serial");
        this.ownerKey = new NamespacedKey(plugin, "media_issuer");
        load();
    }

    public Path getRoot() { return root; }

    public synchronized void load() {
        try {
            Files.createDirectories(root.resolve("audio"));
            Files.createDirectories(root.resolve("images"));
            Files.createDirectories(root.resolve("gifs"));
            Files.createDirectories(root.resolve("videos"));
            Path file = plugin.getDataFolder().toPath().resolve("media-library.yml");
            if (Files.exists(file)) catalogue.load(file.toFile());
            assets.clear();
            var section = catalogue.getConfigurationSection("assets");
            if (section == null) return;
            for (String id : section.getKeys(false)) {
                String type = catalogue.getString("assets." + id + ".type", "");
                String name = catalogue.getString("assets." + id + ".file", "");
                String title = catalogue.getString("assets." + id + ".title", id);
                String publicUrl = catalogue.getString("assets." + id + ".public-url", "");
                if (!validId(id) || !validType(type) || !safeFile(type, name)) continue;
                Path candidate = root.resolve(folder(type)).resolve(name).normalize();
                if (!candidate.startsWith(root) || !Files.isRegularFile(candidate) || Files.isSymbolicLink(candidate)) continue;
                assets.put(id, new Asset(id, type, name, title, publicUrl));
            }
        } catch (Exception ex) {
            plugin.getLogger().severe("Could not load media library: " + ex.getMessage());
        }
    }

    public synchronized boolean register(String id, String type, String filename, String title) throws IOException {
        id = id.toLowerCase(Locale.ROOT);
        type = type.toLowerCase(Locale.ROOT);
        if (!validId(id) || !validType(type) || !safeFile(type, filename)) return false;
        Path file = root.resolve(folder(type)).resolve(filename).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file) || Files.isSymbolicLink(file)) return false;
        long limit = type.equals("video") ? 128L * 1024 * 1024 : type.equals("audio") ? 32L * 1024 * 1024 : 12L * 1024 * 1024;
        if (Files.size(file) <= 0 || Files.size(file) > limit) return false;
        catalogue.set("assets." + id + ".type", type);
        catalogue.set("assets." + id + ".file", filename);
        catalogue.set("assets." + id + ".title", title == null || title.isBlank() ? id : title);
        catalogue.save(plugin.getDataFolder().toPath().resolve("media-library.yml").toFile());
        assets.put(id, new Asset(id, type, filename, title == null || title.isBlank() ? id : title, catalogue.getString("assets." + id + ".public-url", "")));
        return true;
    }

    public synchronized boolean setPublicUrl(String id, String rawUrl) throws IOException {
        Asset asset = get(id);
        if (asset == null || !validPublicUrl(rawUrl, asset.type())) return false;
        String url = java.net.URI.create(rawUrl).toASCIIString();
        catalogue.set("assets." + asset.id() + ".public-url", url);
        catalogue.save(plugin.getDataFolder().toPath().resolve("media-library.yml").toFile());
        assets.put(asset.id(), new Asset(asset.id(), asset.type(), asset.file(), asset.title(), url));
        return true;
    }

    private static boolean validPublicUrl(String raw, String type) {
        try {
            java.net.URI uri = java.net.URI.create(raw);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) return false;
            String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
            return switch (type) {
                case "audio" -> path.endsWith(".ogg") || path.endsWith(".mp3") || path.endsWith(".wav");
                case "image" -> path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg");
                case "gif" -> path.endsWith(".gif");
                case "video" -> path.endsWith(".mp4");
                default -> false;
            };
        } catch (IllegalArgumentException ex) { return false; }
    }

    public synchronized Asset get(String id) { return assets.get(id.toLowerCase(Locale.ROOT)); }
    public synchronized Map<String, Asset> all() { return Map.copyOf(assets); }

    public ItemStack createPrize(String id, String kind) {
        Asset asset = get(id);
        if (asset == null) return null;
        Material material;
        if (kind.equalsIgnoreCase("disc") && asset.type().equals("audio")) material = Material.MUSIC_DISC_13;
        else if (kind.equalsIgnoreCase("painting") && (asset.type().equals("image") || asset.type().equals("gif") || asset.type().equals("video"))) material = Material.PAINTING;
        else return null;
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§d" + asset.title());
        meta.setLore(java.util.List.of("§7Recuerdo oficial de AETHERIUM", "§8Contenido: §f" + asset.type(),
                "§8ID: §7" + asset.id(), "§6Premio creado por el Arquitecto"));
        meta.getPersistentDataContainer().set(assetKey, PersistentDataType.STRING, asset.id());
        meta.getPersistentDataContainer().set(serialKey, PersistentDataType.STRING, UUID.randomUUID().toString());
        meta.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING, "AETHERIUM");
        item.setItemMeta(meta);
        return item;
    }

    public String getOfficialAssetId(ItemStack item) {
        if (!isOfficialPrize(item)) return null;
        return item.getItemMeta().getPersistentDataContainer().get(assetKey, PersistentDataType.STRING);
    }

    public String getOfficialSerial(ItemStack item) {
        if (!isOfficialPrize(item)) return null;
        return item.getItemMeta().getPersistentDataContainer().get(serialKey, PersistentDataType.STRING);
    }

    public boolean isOfficialPrize(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        String id = item.getItemMeta().getPersistentDataContainer().get(assetKey, PersistentDataType.STRING);
        String serial = item.getItemMeta().getPersistentDataContainer().get(serialKey, PersistentDataType.STRING);
        return id != null && serial != null && get(id) != null;
    }

    private static boolean validId(String id) { return id != null && id.matches("[a-zA-Z0-9_-]{1,40}"); }
    private static boolean validType(String type) { return java.util.Set.of("audio", "image", "gif", "video").contains(type); }
    private static String folder(String type) { return switch (type) { case "audio" -> "audio"; case "image" -> "images"; case "gif" -> "gifs"; default -> "videos"; }; }
    private static boolean safeFile(String type, String name) {
        if (name == null || !name.matches("[A-Za-z0-9._-]{1,120}") || name.contains("..")) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        return switch (type) {
            case "audio" -> lower.endsWith(".ogg") || lower.endsWith(".mp3") || lower.endsWith(".wav");
            case "image" -> lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg");
            case "gif" -> lower.endsWith(".gif");
            case "video" -> lower.endsWith(".mp4");
            default -> false;
        };
    }
}

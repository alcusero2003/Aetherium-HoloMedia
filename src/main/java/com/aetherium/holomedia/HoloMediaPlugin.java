package com.aetherium.holomedia;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

public final class HoloMediaPlugin extends JavaPlugin implements Listener {
    public static final String ANCHOR_TAG = "aetherium_holomedia_anchor";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        var command = getCommand("holomedia");
        if (command == null) {
            getLogger().severe("Command 'holomedia' is missing from plugin.yml; disabling.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        command.setExecutor(new HoloMediaCommand(this));
        command.setTabCompleter(new HoloMediaTabCompleter(this));
        getServer().getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTask(this, this::restoreLoadedAnchors);
        var displays = getConfig().getConfigurationSection("displays");
        int count = displays == null ? 0 : displays.getKeys(false).size();
        getLogger().info("Aetherium HoloMedia enabled. Display registry loaded: " + count);
    }

    public void reloadSettings() {
        reloadConfig();
        restoreLoadedAnchors();
    }

    private void restoreLoadedAnchors() {
        var section = getConfig().getConfigurationSection("displays");
        if (section == null) return;
        for (String id : section.getKeys(false)) ensureAnchor(id);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        var section = getConfig().getConfigurationSection("displays");
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            if (event.getWorld().getName().equals(getConfig().getString("displays." + id + ".world"))) ensureAnchor(id);
        }
    }

    /** Creates or repairs the invisible world-space anchor consumed by the optional Fabric renderer. */
    public void ensureAnchor(String id) {
        String path = "displays." + id;
        String worldName = getConfig().getString(path + ".world");
        World world = worldName == null ? null : Bukkit.getWorld(worldName);
        if (world == null) return;
        Location location = new Location(world, getConfig().getDouble(path + ".x"),
                getConfig().getDouble(path + ".y"), getConfig().getDouble(path + ".z"));
        Entity existing = null;
        String rawUuid = getConfig().getString(path + ".anchor-uuid", "");
        try {
            if (!rawUuid.isBlank()) existing = Bukkit.getEntity(UUID.fromString(rawUuid));
        } catch (IllegalArgumentException ignored) { }
        if (existing instanceof TextDisplay display && display.getWorld().equals(world) && display.isValid()) {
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

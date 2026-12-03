package com.aetherium.holomedia;

import org.bukkit.plugin.java.JavaPlugin;

public final class HoloMediaPlugin extends JavaPlugin {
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
        var displays = getConfig().getConfigurationSection("displays");
        int count = displays == null ? 0 : displays.getKeys(false).size();
        getLogger().info("Aetherium HoloMedia enabled. Display registry loaded: " + count);
    }

    public void reloadSettings() { reloadConfig(); }
}

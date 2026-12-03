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
        getLogger().info("Aetherium HoloMedia enabled. Display registry loaded: " + getConfig().getConfigurationSection("displays").getKeys(false).size());
    }

    public void reloadSettings() {
        reloadConfig();
    }
}

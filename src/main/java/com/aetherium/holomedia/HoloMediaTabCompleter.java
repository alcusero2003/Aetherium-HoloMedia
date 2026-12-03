package com.aetherium.holomedia;

import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public final class HoloMediaTabCompleter implements TabCompleter {
    private final HoloMediaPlugin plugin;
    public HoloMediaTabCompleter(HoloMediaPlugin plugin) { this.plugin = plugin; }
    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("holomedia.admin")) return List.of();
        if (args.length == 1) return List.of("help", "panel", "transition", "library", "setasset", "prize", "wizard", "status", "create", "set", "size", "remove", "list", "reload")
                .stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        if (args.length == 2 && args[0].equalsIgnoreCase("transition")) return List.of("on", "off", "status", "teleports", "world-change", "join")
                .stream().filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        if (args.length == 3 && args[0].equalsIgnoreCase("transition")
                && (args[1].equalsIgnoreCase("teleports") || args[1].equalsIgnoreCase("world-change") || args[1].equalsIgnoreCase("join"))) return List.of("on", "off");
        if (args.length == 2 && args[0].equalsIgnoreCase("library")) return List.of("list", "add", "url");
        if (args.length == 3 && args[0].equalsIgnoreCase("setasset")) {
            return plugin.mediaLibrary().all().keySet().stream().toList();
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("library") && args[1].equalsIgnoreCase("url")) {
            return plugin.mediaLibrary().all().keySet().stream().toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("wizard")) return List.of("create", "edit", "remove", "size", "position", "orientation", "height")
                .stream().filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        if (args.length == 3 && args[0].equalsIgnoreCase("set")) return List.of("image", "video", "youtube", "audio", "external");
        if (args.length == 2 && (args[0].equalsIgnoreCase("set") || args[0].equalsIgnoreCase("remove") || args[0].equalsIgnoreCase("size"))) {
            var section = plugin.getConfig().getConfigurationSection("displays");
            return section == null ? List.of() : section.getKeys(false).stream().toList();
        }
        return List.of();
    }
}

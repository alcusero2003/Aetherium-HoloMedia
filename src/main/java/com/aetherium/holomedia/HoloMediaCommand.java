package com.aetherium.holomedia;

import java.net.URI;
import java.util.Locale;
import java.util.Set;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class HoloMediaCommand implements CommandExecutor {
    private static final Set<String> YOUTUBE_HOSTS = Set.of(
            "youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be",
            "youtube-nocookie.com", "www.youtube-nocookie.com");
    private final HoloMediaPlugin plugin;

    public HoloMediaCommand(HoloMediaPlugin plugin) { this.plugin = plugin; }

    private void info(CommandSender sender, String message) {
        sender.sendMessage(ChatColor.DARK_PURPLE + "[AETHERIUM] " + ChatColor.LIGHT_PURPLE + message);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            info(sender, "/hm panel | status | create <id> | set <id> <image|video|youtube|audio> <https-url> | remove <id> | list | reload");
            return true;
        }
        if (args[0].equalsIgnoreCase("status")) {
            var displays = plugin.getConfig().getConfigurationSection("displays");
            int count = displays == null ? 0 : displays.getKeys(false).size();
            info(sender, "Activo. Registros: " + count + ". La reproducción avanzada requiere el mod cliente compatible.");
            return true;
        }
        if (!sender.hasPermission("holomedia.admin")) { info(sender, "No tienes permiso para administrar HoloMedia."); return true; }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "panel" -> {
                if (!(sender instanceof Player player)) { info(sender, "El panel debe abrirlo un jugador."); return true; }
                if (!plugin.getServer().getPluginManager().isPluginEnabled("AetheriumGUIBridge")
                        || plugin.getServer().getPluginCommand("agui") == null) {
                    info(sender, "AetheriumGUIBridge no está instalado o habilitado. Usa /hm help mientras tanto.");
                    return true;
                }
                player.performCommand("agui holomedia");
                info(sender, "Panel HoloMedia del Arquitecto abierto desde AetheriumGUIBridge.");
            }
            case "create" -> {
                if (!(sender instanceof Player player)) { info(sender, "Este comando debe ejecutarlo un jugador."); return true; }
                if (args.length != 2 || !validId(args[1])) { info(sender, "Uso: /hm create <id> (a-z, 0-9, guion; 32 caracteres máx.)"); return true; }
                String path = "displays." + args[1].toLowerCase(Locale.ROOT);
                if (plugin.getConfig().contains(path)) { info(sender, "Ya existe ese identificador."); return true; }
                Location l = player.getLocation();
                plugin.getConfig().set(path + ".world", l.getWorld().getName());
                plugin.getConfig().set(path + ".x", l.getX());
                plugin.getConfig().set(path + ".y", l.getY());
                plugin.getConfig().set(path + ".z", l.getZ());
                plugin.getConfig().set(path + ".type", "unset");
                plugin.getConfig().set(path + ".source", "");
                plugin.saveConfig();
                plugin.ensureAnchor(args[1].toLowerCase(Locale.ROOT));
                plugin.syncAllPlayers();
                info(sender, "Pantalla registrada con ancla invisible para el renderizador Fabric. Ahora usa /hm set.");
            }
            case "set" -> {
                if (args.length != 4) { info(sender, "Uso: /hm set <id> <image|video|youtube|audio> <https-url>"); return true; }
                String id = args[1].toLowerCase(Locale.ROOT), type = args[2].toLowerCase(Locale.ROOT), path = "displays." + id;
                if (!plugin.getConfig().contains(path)) { info(sender, "No existe esa pantalla."); return true; }
                if (!type.matches("image|video|youtube|audio")) { info(sender, "Tipo no válido."); return true; }
                URI uri;
                try {
                    uri = URI.create(args[3]);
                    if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                            || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) {
                        throw new IllegalArgumentException();
                    }
                } catch (IllegalArgumentException ex) {
                    info(sender, "La fuente debe ser una URL HTTPS válida en el puerto estándar.");
                    return true;
                }
                if (type.equals("youtube") && !YOUTUBE_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT))) {
                    info(sender, "Para el tipo youtube usa un enlace de youtube.com o youtu.be.");
                    return true;
                }
                plugin.getConfig().set(path + ".type", type);
                plugin.getConfig().set(path + ".source", uri.toASCIIString());
                plugin.saveConfig();
                plugin.ensureAnchor(id);
                plugin.syncAllPlayers();
                info(sender, "Fuente guardada. YouTube requiere un reproductor oficial compatible; si no está disponible se abrirá externamente.");
            }
            case "remove" -> {
                if (args.length != 2) { info(sender, "Uso: /hm remove <id>"); return true; }
                String path = "displays." + args[1].toLowerCase(Locale.ROOT);
                if (!plugin.getConfig().contains(path)) { info(sender, "No existe esa pantalla."); return true; }
                plugin.removeAnchor(args[1].toLowerCase(Locale.ROOT));
                plugin.getConfig().set(path, null);
                plugin.saveConfig();
                plugin.syncAllPlayers();
                info(sender, "Pantalla eliminada.");
            }
            case "list" -> {
                var section = plugin.getConfig().getConfigurationSection("displays");
                if (section == null || section.getKeys(false).isEmpty()) { info(sender, "Todavía no hay pantallas registradas."); return true; }
                info(sender, "Pantallas: " + String.join(", ", section.getKeys(false)));
            }
            case "reload" -> { plugin.reloadSettings(); info(sender, "Configuración recargada."); }
            default -> info(sender, "Subcomando desconocido. Usa /hm help.");
        }
        return true;
    }

    private boolean validId(String id) { return id.length() <= 32 && id.matches("[A-Za-z0-9_-]+"); }
}

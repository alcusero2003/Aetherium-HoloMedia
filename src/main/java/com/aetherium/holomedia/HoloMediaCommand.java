package com.aetherium.holomedia;

import java.net.URI;
import java.util.Locale;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class HoloMediaCommand implements CommandExecutor {
    private final HoloMediaPlugin plugin;

    public HoloMediaCommand(HoloMediaPlugin plugin) { this.plugin = plugin; }

    private void info(CommandSender sender, String message) {
        sender.sendMessage(ChatColor.DARK_PURPLE + "[AETHERIUM] " + ChatColor.LIGHT_PURPLE + message);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            info(sender, "/hm status | create <id> | set <id> <image|video|youtube|audio> <https-url> | remove <id> | list | reload");
            return true;
        }
        if (args[0].equalsIgnoreCase("status")) {
            int count = plugin.getConfig().getConfigurationSection("displays") == null ? 0 : plugin.getConfig().getConfigurationSection("displays").getKeys(false).size();
            info(sender, "Activo. Registros: " + count + ". La reproducción avanzada requiere el mod cliente compatible.");
            return true;
        }
        if (!sender.hasPermission("holomedia.admin")) { info(sender, "No tienes permiso para administrar HoloMedia."); return true; }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "create" -> {
                if (!(sender instanceof Player player)) { info(sender, "Este comando debe ejecutarlo un jugador."); return true; }
                if (args.length != 2 || !validId(args[1])) { info(sender, "Uso: /hm create <id> (a-z, 0-9, guion; 32 caracteres máx.)"); return true; }
                String path = "displays." + args[1].toLowerCase(Locale.ROOT);
                if (plugin.getConfig().contains(path)) { info(sender, "Ya existe ese identificador."); return true; }
                Location l = player.getLocation();
                plugin.getConfig().set(path + ".world", l.getWorld().getName());
                plugin.getConfig().set(path + ".x", l.getX()); plugin.getConfig().set(path + ".y", l.getY()); plugin.getConfig().set(path + ".z", l.getZ());
                plugin.getConfig().set(path + ".type", "unset"); plugin.getConfig().set(path + ".source", "");
                plugin.saveConfig(); info(sender, "Pantalla '" + args[1] + "' registrada en tu ubicación. Ahora usa /hm set.");
            }
            case "set" -> {
                if (args.length != 4) { info(sender, "Uso: /hm set <id> <image|video|youtube|audio> <https-url>"); return true; }
                String id = args[1].toLowerCase(Locale.ROOT), type = args[2].toLowerCase(Locale.ROOT), path = "displays." + id;
                if (!plugin.getConfig().contains(path)) { info(sender, "No existe esa pantalla."); return true; }
                if (!type.matches("image|video|youtube|audio")) { info(sender, "Tipo no válido."); return true; }
                try {
                    URI uri = URI.create(args[3]);
                    if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) throw new IllegalArgumentException();
                } catch (IllegalArgumentException ex) { info(sender, "La fuente debe ser una URL HTTPS válida."); return true; }
                plugin.getConfig().set(path + ".type", type); plugin.getConfig().set(path + ".source", args[3]); plugin.saveConfig();
                info(sender, "Fuente guardada. La reproducción depende del soporte del cliente y del proveedor.");
            }
            case "remove" -> {
                if (args.length != 2) { info(sender, "Uso: /hm remove <id>"); return true; }
                String path = "displays." + args[1].toLowerCase(Locale.ROOT);
                if (!plugin.getConfig().contains(path)) { info(sender, "No existe esa pantalla."); return true; }
                plugin.getConfig().set(path, null); plugin.saveConfig(); info(sender, "Pantalla eliminada.");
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

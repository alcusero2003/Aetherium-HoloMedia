package com.aetherium.holomedia;

import io.papermc.paper.event.player.AsyncChatEvent;
import java.net.URI;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.bukkit.inventory.ItemStack;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class HoloMediaCommand implements CommandExecutor, Listener {
    private static final Set<String> YOUTUBE_HOSTS = Set.of(
            "youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be",
            "youtube-nocookie.com", "www.youtube-nocookie.com");
    private final HoloMediaPlugin plugin;
    private final ConcurrentHashMap<UUID, WizardSession> sessions = new ConcurrentHashMap<>();

    private static final class WizardSession {
        private final String mode;
        private String step;
        private String id;
        private String type;
        private double width;
        private double yaw;
        private WizardSession(String mode, String step) { this.mode = mode; this.step = step; }
    }

    public HoloMediaCommand(HoloMediaPlugin plugin) { this.plugin = plugin; }

    private void info(CommandSender sender, String message) {
        sender.sendMessage(ChatColor.DARK_PURPLE + "[AETHERIUM] " + ChatColor.LIGHT_PURPLE + message);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            info(sender, "/hm panel | transition <mensaje>|on|off|status|teleports <on|off>|world-change <on|off>|join <on|off> | library list | library add <id> <tipo> <archivo> | library url <id> <https-url> | setasset <pantalla> <asset> | prize <id> <disc|painting> | wizard <create|edit|size|position|orientation|height|remove> | orientation <id> <yaw> <pitch> | height <id> <offset> | status | create <id> | set <id> <image|video|youtube|audio|external> <https-url> | size <id> <ancho> <alto> | remove <id> | list | reload");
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
            case "transition" -> {
                if (args.length == 1 || args[1].equalsIgnoreCase("status")) {
                    info(sender, "Transiciones: " + (plugin.getConfig().getBoolean("transitions.enabled", true) ? "activadas" : "desactivadas")
                            + " · teletransportes: " + (plugin.getConfig().getBoolean("transitions.teleports", true) ? "ON" : "OFF")
                            + " · cambio de mundo: " + (plugin.getConfig().getBoolean("transitions.world-change", true) ? "ON" : "OFF"));
                    return true;
                }
                if (args.length == 2 && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                    plugin.getConfig().set("transitions.enabled", args[1].equalsIgnoreCase("on"));
                    plugin.saveConfig();
                    info(sender, "Transiciones automáticas " + (args[1].equalsIgnoreCase("on") ? "activadas." : "desactivadas."));
                    return true;
                }
                if (args.length == 3 && (args[1].equalsIgnoreCase("teleports") || args[1].equalsIgnoreCase("world-change") || args[1].equalsIgnoreCase("join"))
                        && (args[2].equalsIgnoreCase("on") || args[2].equalsIgnoreCase("off"))) {
                    plugin.getConfig().set("transitions." + args[1].toLowerCase(Locale.ROOT), args[2].equalsIgnoreCase("on"));
                    plugin.saveConfig();
                    info(sender, "Opción " + args[1] + " actualizada a " + args[2].toUpperCase(Locale.ROOT) + ".");
                    return true;
                }
                String message = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
                plugin.broadcastTransition(message);
                info(sender, "Anuncio de transición enviado a todos los clientes Fabric conectados. Los jugadores sin el mod no reciben esta presentación.");
            }
            case "library" -> {
                if (args.length == 1 || args[1].equalsIgnoreCase("list")) {
                    var assets = plugin.mediaLibrary().all();
                    info(sender, "Biblioteca oficial: " + assets.size() + " recursos.");
                    for (var asset : assets.values()) info(sender, asset.id() + " · " + asset.type() + " · " + asset.title());
                } else if (args.length == 5 && args[1].equalsIgnoreCase("add")) {
                    try {
                        boolean added = plugin.mediaLibrary().register(args[2], args[3], args[4], args[2]);
                        info(sender, added ? "Contenido registrado en la biblioteca del servidor." : "No se pudo registrar. Comprueba tipo, archivo, extensión y límites.");
                    } catch (Exception ex) { info(sender, "Error al registrar el archivo: " + ex.getMessage()); }
                } else if (args.length == 4 && args[1].equalsIgnoreCase("url")) {
                    try {
                        boolean updated = plugin.mediaLibrary().setPublicUrl(args[2], args[3]);
                        info(sender, updated ? "URL pública HTTPS asociada al recurso." : "No se pudo asociar: revisa ID, HTTPS y extensión del tipo.");
                    } catch (Exception ex) { info(sender, "Error al guardar URL: " + ex.getMessage()); }
                } else { info(sender, "Uso: /hm library list | add <id> <audio|image|gif|video> <archivo> | url <id> <https-url>"); }
            }
            case "setasset" -> {
                if (args.length != 3) { info(sender, "Uso: /hm setasset <pantalla> <asset>"); return true; }
                String display = args[1].toLowerCase(Locale.ROOT);
                if (!plugin.getConfig().contains("displays." + display)) { info(sender, "No existe esa pantalla."); return true; }
                var asset = plugin.mediaLibrary().get(args[2]);
                if (asset == null) {
                    info(sender, "El recurso no existe en la biblioteca oficial.");
                    return true;
                }
                String displayType = asset.type().equals("gif") ? "image" : asset.type();
                plugin.getConfig().set("displays." + display + ".type", displayType);
                plugin.getConfig().set("displays." + display + ".source", "aetherium://asset/" + asset.id());
                plugin.getConfig().set("displays." + display + ".asset-id", asset.id());
                if (asset.type().equals("audio")) {
                    plugin.getConfig().set("displays." + display + ".audio-start-ms", System.currentTimeMillis());
                } else {
                    plugin.getConfig().set("displays." + display + ".audio-start-ms", null);
                }
                plugin.saveConfig();
                plugin.ensureAnchor(display);
                plugin.syncAllPlayers();
                info(sender, "Recurso oficial " + asset.id() + " asignado a " + display + ". El servidor lo distribuirá directamente a los clientes Fabric compatibles.");
            }
            case "prize" -> {
                if (!(sender instanceof Player player) || args.length != 3) { info(sender, "Uso: /hm prize <id> <disc|painting> (en juego)"); return true; }
                ItemStack prize = plugin.mediaLibrary().createPrize(args[1], args[2]);
                if (prize == null) { info(sender, "No existe el recurso o el tipo de premio no coincide con su contenido."); return true; }
                var leftovers = player.getInventory().addItem(prize);
                leftovers.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
                info(player, "Premio oficial creado y entregado: " + args[1] + ".");
            }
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
            case "wizard" -> {
                if (!(sender instanceof Player player)) { info(sender, "El asistente debe ejecutarlo un jugador."); return true; }
                if (args.length != 2 || !Set.of("create", "edit", "size", "position", "orientation", "height", "remove").contains(args[1].toLowerCase(Locale.ROOT))) {
                    info(sender, "Uso: /hm wizard <create|edit|size|position|orientation|height|remove>"); return true;
                }
                startWizard(player, args[1].toLowerCase(Locale.ROOT));
            }
            case "create" -> {
                if (!(sender instanceof Player player)) { info(sender, "Este comando debe ejecutarlo un jugador."); return true; }
                if (args.length != 2 || !validId(args[1])) { info(sender, "Uso: /hm create <id> (a-z, 0-9, guion; 32 caracteres máx.)"); return true; }
                String id = args[1].toLowerCase(Locale.ROOT), path = "displays." + id;
                if (plugin.getConfig().contains(path)) { info(sender, "Ya existe ese identificador."); return true; }
                saveNewDisplay(player, id, "unset", "");
                info(sender, "Pantalla registrada. Puedes configurarla desde /hm panel o con /hm wizard edit.");
            }
            case "set" -> {
                if (args.length != 4) { info(sender, "Uso: /hm set <id> <image|video|youtube|audio|external> <https-url>"); return true; }
                String id = args[1].toLowerCase(Locale.ROOT), type = args[2].toLowerCase(Locale.ROOT), path = "displays." + id;
                if (!plugin.getConfig().contains(path)) { info(sender, "No existe esa pantalla."); return true; }
                if (!validType(type) || !validSource(type, args[3])) { info(sender, "Tipo o URL no válido. Usa una URL HTTPS directa; YouTube debe pertenecer a youtube.com o youtu.be."); return true; }
                saveSource(id, type, args[3]);
                info(sender, "Fuente guardada y sincronizada con los clientes conectados.");
            }
            case "size" -> {
                if (args.length != 4) { info(sender, "Uso: /hm size <id> <ancho> <alto> (0.25 a 16 bloques)"); return true; }
                String id = args[1].toLowerCase(Locale.ROOT), path = "displays." + id;
                if (!plugin.getConfig().contains(path)) { info(sender, "No existe esa pantalla."); return true; }
                try {
                    double width = Double.parseDouble(args[2]), height = Double.parseDouble(args[3]);
                    if (!Double.isFinite(width) || !Double.isFinite(height) || width < 0.25 || width > 16 || height < 0.25 || height > 16) throw new NumberFormatException();
                    plugin.getConfig().set(path + ".width", width);
                    plugin.getConfig().set(path + ".height", height);
                    plugin.saveConfig();
                    plugin.syncAllPlayers();
                    info(sender, "Tamaño global actualizado a " + width + " × " + height + " bloques y sincronizado.");
                } catch (NumberFormatException ex) { info(sender, "Ancho y alto deben ser números entre 0.25 y 16."); }
            }
            case "remove" -> {
                if (args.length != 2) { info(sender, "Uso: /hm remove <id>"); return true; }
                removeDisplay(sender, args[1]);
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

    private void startWizard(Player player, String mode) {
        String firstStep = mode.equals("create") ? "id" : mode.equals("edit") ? "edit-id" : mode.equals("size") ? "size-id" : mode.equals("position") ? "position-id" : mode.equals("orientation") ? "orientation-id" : mode.equals("height") ? "height-id" : "remove-id";
        WizardSession session = new WizardSession(mode, firstStep);
        sessions.put(player.getUniqueId(), session);
        player.closeInventory();
        if (mode.equals("create")) info(player, "ASISTENTE · Escribe el identificador (ej. lobby_promo). Escribe cancelar para salir.");
        else if (mode.equals("edit")) info(player, "ASISTENTE · Escribe el ID de la pantalla que quieres configurar.");
        else if (mode.equals("size")) info(player, "ASISTENTE DE TAMAÑO · Escribe el ID de la pantalla cuyo tamaño global quieres cambiar.");
        else if (mode.equals("position")) info(player, "ASISTENTE DE POSICIÓN · Escribe el ID de la pantalla que quieres mover.");
        else if (mode.equals("orientation")) info(player, "ASISTENTE DE ORIENTACIÓN · Escribe el ID de la pantalla que quieres orientar.");
        else if (mode.equals("height")) info(player, "AJUSTE DE ALTURA · Escribe el ID de la pantalla que quieres ajustar.");
        else info(player, "ASISTENTE · Escribe el ID de la pantalla que quieres eliminar.");
    }

    @EventHandler
    public void onWizardChat(AsyncChatEvent event) {
        WizardSession session = sessions.get(event.getPlayer().getUniqueId());
        if (session == null) return;
        event.setCancelled(true);
        String input = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        Bukkit.getScheduler().runTask(plugin, () -> advanceWizard(event.getPlayer(), session, input));
    }

    private void advanceWizard(Player player, WizardSession session, String input) {
        if (!player.isOnline() || sessions.get(player.getUniqueId()) != session) return;
        if (input.equalsIgnoreCase("cancelar")) {
            sessions.remove(player.getUniqueId());
            info(player, "Asistente cancelado.");
            return;
        }
        switch (session.step) {
            case "id" -> {
                if (!validId(input)) { info(player, "ID inválido. Usa letras, números, guion o guion bajo (máx. 32)."); return; }
                session.id = input.toLowerCase(Locale.ROOT);
                if (plugin.getConfig().contains("displays." + session.id)) { info(player, "Ese ID ya existe. Escribe otro."); return; }
                askType(player, session);
            }
            case "edit-id", "size-id", "position-id", "orientation-id", "height-id", "remove-id" -> {
                if (!validId(input) || !plugin.getConfig().contains("displays." + input.toLowerCase(Locale.ROOT))) {
                    info(player, "No encuentro esa pantalla. Comprueba el ID e inténtalo otra vez."); return;
                }
                session.id = input.toLowerCase(Locale.ROOT);
                if (session.step.equals("remove-id")) {
                    removeDisplay(player, session.id);
                    sessions.remove(player.getUniqueId());
                } else if (session.step.equals("position-id")) {
                    session.step = "position-confirm";
                    info(player, "Colócate exactamente donde debe quedar el centro del holograma (en el mundo y altura deseados) y escribe AQUÍ. Escribe cancelar para salir.");
                } else if (session.step.equals("orientation-id")) {
                    session.step = "yaw";
                    info(player, "Introduce la orientación horizontal YAW en grados (-180 a 180). 0 = sur; 90 = oeste; -90 = este; 180 = norte.");
                } else if (session.step.equals("height-id")) {
                    session.step = "y-offset";
                    info(player, "Introduce el ajuste vertical en bloques (-16 a 16). Ejemplo: 0.25 sube un cuarto de bloque; -0.25 baja.");
                } else if (session.step.equals("size-id")) {
                    session.step = "width";
                    info(player, "Introduce el ANCHO en bloques (0.25 a 16). Ejemplo: 4");
                } else askType(player, session);
            }
            case "position-confirm" -> {
                if (!input.equalsIgnoreCase("aqui") && !input.equalsIgnoreCase("aquí")) {
                    info(player, "Cuando estés en la ubicación final, escribe AQUÍ. También puedes escribir cancelar."); return;
                }
                Location target = player.getLocation();
                String path = "displays." + session.id;
                plugin.getConfig().set(path + ".world", target.getWorld().getName());
                plugin.getConfig().set(path + ".x", target.getX());
                plugin.getConfig().set(path + ".y", target.getY());
                plugin.getConfig().set(path + ".z", target.getZ());
                plugin.saveConfig();
                plugin.ensureAnchor(session.id);
                plugin.syncAllPlayers();
                info(player, "Posición global de " + session.id + " actualizada en " + target.getWorld().getName() + " (" + String.format(Locale.ROOT, "%.2f, %.2f, %.2f", target.getX(), target.getY(), target.getZ()) + "). Clientes compatibles sincronizados.");
                sessions.remove(player.getUniqueId());
            }
            case "yaw" -> {
                try {
                    double yaw = Double.parseDouble(input);
                    if (!Double.isFinite(yaw) || yaw < -180 || yaw > 180) throw new NumberFormatException();
                    session.yaw = yaw;
                    session.step = "pitch";
                    info(player, "Yaw guardado provisionalmente. Introduce la inclinación PITCH (-90 a 90). 0 = vertical; positivo inclina hacia abajo.");
                } catch (NumberFormatException ex) { info(player, "Yaw inválido. Usa un número entre -180 y 180."); }
            }
            case "pitch" -> {
                try {
                    double pitch = Double.parseDouble(input);
                    if (!Double.isFinite(pitch) || pitch < -90 || pitch > 90) throw new NumberFormatException();
                    String path = "displays." + session.id;
                    plugin.getConfig().set(path + ".yaw", session.yaw);
                    plugin.getConfig().set(path + ".pitch", pitch);
                    plugin.getConfig().set(path + ".billboard", false);
                    plugin.saveConfig();
                    plugin.syncAllPlayers();
                    info(player, "Orientación fija aplicada a " + session.id + ": yaw " + session.yaw + "°, pitch " + pitch + "°. El panel ya no seguirá la cámara.");
                    sessions.remove(player.getUniqueId());
                } catch (NumberFormatException ex) { info(player, "Pitch inválido. Usa un número entre -90 y 90."); }
            }
            case "y-offset" -> {
                try {
                    double offset = Double.parseDouble(input);
                    if (!Double.isFinite(offset) || offset < -16 || offset > 16) throw new NumberFormatException();
                    String path = "displays." + session.id;
                    plugin.getConfig().set(path + ".y-offset", offset);
                    plugin.saveConfig();
                    plugin.syncAllPlayers();
                    info(player, "Altura fina aplicada a " + session.id + ": " + (offset >= 0 ? "+" : "") + offset + " bloques respecto a su posición base.");
                    sessions.remove(player.getUniqueId());
                } catch (NumberFormatException ex) { info(player, "Ajuste inválido. Usa un número entre -16 y 16."); }
            }
            case "width" -> {
                try {
                    double width = Double.parseDouble(input);
                    if (!Double.isFinite(width) || width < 0.25 || width > 16) throw new NumberFormatException();
                    session.width = width;
                    session.step = "height";
                    info(player, "Ancho guardado provisionalmente. Introduce el ALTO en bloques (0.25 a 16). Ejemplo: 2");
                } catch (NumberFormatException ex) { info(player, "Ancho inválido. Introduce un número entre 0.25 y 16."); }
            }
            case "height" -> {
                try {
                    double height = Double.parseDouble(input);
                    if (!Double.isFinite(height) || height < 0.25 || height > 16) throw new NumberFormatException();
                    plugin.getConfig().set("displays." + session.id + ".width", session.width);
                    plugin.getConfig().set("displays." + session.id + ".height", height);
                    plugin.saveConfig();
                    plugin.syncAllPlayers();
                    info(player, "Tamaño global aplicado a " + session.id + ": " + plugin.getConfig().getDouble("displays." + session.id + ".width", 3.0) + " × " + height + " bloques. Todos los clientes compatibles recibieron la actualización.");
                    sessions.remove(player.getUniqueId());
                } catch (NumberFormatException ex) { info(player, "Alto inválido. Introduce un número entre 0.25 y 16."); }
            }
            case "type" -> {
                String type = input.toLowerCase(Locale.ROOT);
                if (!validType(type)) { info(player, "Tipo no válido. Escribe image, video, youtube, audio o external."); return; }
                session.type = type;
                session.step = "url";
                info(player, "Ahora pega la URL HTTPS de la fuente. Para imágenes usa un enlace directo al archivo. Escribe cancelar para salir.");
            }
            case "url" -> {
                if (!validSource(session.type, input)) { info(player, "URL no válida para " + session.type + ". Debe ser HTTPS; YouTube debe ser youtube.com o youtu.be. Inténtalo de nuevo."); return; }
                if (session.mode.equals("create")) {
                    saveNewDisplay(player, session.id, session.type, input);
                    info(player, "¡Pantalla " + session.id + " creada y configurada!");
                } else {
                    saveSource(session.id, session.type, input);
                    info(player, "¡Pantalla " + session.id + " actualizada y sincronizada!");
                }
                sessions.remove(player.getUniqueId());
            }
            default -> sessions.remove(player.getUniqueId());
        }
    }

    private void askType(Player player, WizardSession session) {
        session.step = "type";
        info(player, "Elige: image, video, youtube, audio o external (página de un servicio externo).");
    }

    private void saveNewDisplay(Player player, String id, String type, String source) {
        Location l = player.getLocation();
        String path = "displays." + id;
        plugin.getConfig().set(path + ".world", l.getWorld().getName());
        plugin.getConfig().set(path + ".x", l.getX());
        plugin.getConfig().set(path + ".y", l.getY());
        plugin.getConfig().set(path + ".z", l.getZ());
        plugin.getConfig().set(path + ".width", 3.0);
        plugin.getConfig().set(path + ".height", 2.0);
        plugin.getConfig().set(path + ".y-offset", 0.0);
        plugin.getConfig().set(path + ".yaw", 0.0);
        plugin.getConfig().set(path + ".pitch", 0.0);
        plugin.getConfig().set(path + ".billboard", true);
        plugin.getConfig().set(path + ".type", type);
        plugin.getConfig().set(path + ".source", source);
        plugin.saveConfig();
        plugin.ensureAnchor(id);
        plugin.syncAllPlayers();
    }

    private void saveSource(String id, String type, String source) {
        String path = "displays." + id;
        plugin.getConfig().set(path + ".type", type);
        plugin.getConfig().set(path + ".source", URI.create(source).toASCIIString());
        plugin.saveConfig();
        plugin.ensureAnchor(id);
        plugin.syncAllPlayers();
    }

    private void removeDisplay(CommandSender sender, String rawId) {
        String id = rawId.toLowerCase(Locale.ROOT), path = "displays." + id;
        if (!plugin.getConfig().contains(path)) { info(sender, "No existe esa pantalla."); return; }
        plugin.removeAnchor(id);
        plugin.getConfig().set(path, null);
        plugin.saveConfig();
        plugin.syncAllPlayers();
        info(sender, "Pantalla eliminada.");
    }

    private boolean validType(String type) { return Set.of("image", "video", "youtube", "audio", "external").contains(type); }
    private boolean validSource(String type, String source) {
        try {
            URI uri = URI.create(source);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) return false;
            return !type.equals("youtube") || YOUTUBE_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) { return false; }
    }
    private boolean validId(String id) { return id.length() <= 32 && id.matches("[A-Za-z0-9_-]+"); }
}

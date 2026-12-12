package vn.liem.liemannouncer.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import vn.liem.liemannouncer.LiemAnnouncerPlugin;
import vn.liem.liemannouncer.config.AnnouncerConfig;
import vn.liem.liemannouncer.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /thongbao toggle [chat|bossbar]
 * /thongbao reload          (admin)
 * /thongbao send <id>       (admin)
 * /thongbao status          (admin)
 * /thongbao list            (admin)
 */
public final class ToggleCommand implements CommandExecutor, TabCompleter {

    private final LiemAnnouncerPlugin plugin;

    public ToggleCommand(LiemAnnouncerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            usage(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "toggle" -> handleToggle(sender, args);
            case "reload" -> handleReload(sender);
            case "send" -> handleSend(sender, args);
            case "status" -> handleStatus(sender);
            case "list" -> handleList(sender);
            case "on", "off" -> handleSet(sender, sub, args);
            default -> usage(sender);
        }
        return true;
    }

    // ---------- TOGGLE ----------

    private void handleToggle(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Text.parse("&cChi nguoi choi moi dung duoc."));
            return;
        }
        if (!player.hasPermission("liemannouncer.toggle")) {
            player.sendMessage(Text.parse(prefix() + "&cBan khong co quyen."));
            return;
        }
        String target = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "all";
        switch (target) {
            case "chat" -> toggleChat(player);
            case "bossbar", "boss" -> toggleBoss(player);
            case "all" -> {
                boolean chatOn = !plugin.storage().isChatDisabled(player.getUniqueId());
                boolean bossOn = !plugin.storage().isBossBarDisabled(player.getUniqueId());
                // Neu dang bat ca hai -> tat ca hai; nguoc lai -> bat ca hai
                boolean turnOff = chatOn && bossOn;
                plugin.storage().setChatDisabled(player.getUniqueId(), turnOff);
                plugin.storage().setBossBarDisabled(player.getUniqueId(), turnOff);
                player.sendMessage(Text.parse(prefix() + (turnOff
                        ? "&eDa TAT&7 ca thong bao chat va bossbar."
                        : "&aDa BAT&7 ca thong bao chat va bossbar.")));
            }
            default -> player.sendMessage(Text.parse(prefix()
                    + "&cDung: &e/tb toggle [chat|bossbar]"));
        }
    }

    private void toggleChat(Player player) {
        boolean now = !plugin.storage().isChatDisabled(player.getUniqueId());
        plugin.storage().setChatDisabled(player.getUniqueId(), now);
        player.sendMessage(Text.parse(prefix() + (now
                ? "&eDa TAT&7 thong bao chat thuong."
                : "&aDa BAT&7 thong bao chat thuong.")
                + " &8(Su kien van hien.)"));
    }

    private void toggleBoss(Player player) {
        boolean now = !plugin.storage().isBossBarDisabled(player.getUniqueId());
        plugin.storage().setBossBarDisabled(player.getUniqueId(), now);
        player.sendMessage(Text.parse(prefix() + (now
                ? "&eDa TAT&7 bossbar thuong."
                : "&aDa BAT&7 bossbar thuong.")
                + " &8(Su kien van hien.)"));
    }

    private void handleSet(CommandSender sender, String mode, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Text.parse("&cChi nguoi choi moi dung duoc."));
            return;
        }
        boolean off = mode.equals("off");
        String target = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "all";
        if (target.equals("chat") || target.equals("all")) {
            plugin.storage().setChatDisabled(player.getUniqueId(), off);
        }
        if (target.equals("bossbar") || target.equals("boss") || target.equals("all")) {
            plugin.storage().setBossBarDisabled(player.getUniqueId(), off);
        }
        player.sendMessage(Text.parse(prefix() + (off ? "&eDa TAT." : "&aDa BAT.")));
    }

    // ---------- ADMIN ----------

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("liemannouncer.admin")) {
            sender.sendMessage(Text.parse(prefix() + "&cBan khong co quyen."));
            return;
        }
        plugin.reloadAll();
        sender.sendMessage(Text.parse(prefix() + "&aDa tai lai config, lich trinh va animation."));
    }

    private void handleSend(CommandSender sender, String[] args) {
        if (!sender.hasPermission("liemannouncer.admin")) {
            sender.sendMessage(Text.parse(prefix() + "&cBan khong co quyen."));
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(Text.parse(prefix() + "&cDung: &e/tb send <id>"));
            return;
        }
        String id = args[1];
        boolean chat = plugin.chatEngine().sendNow(id);
        boolean boss = plugin.bossBarEngine().sendNow(id);
        if (!chat && !boss) {
            sender.sendMessage(Text.parse(prefix() + "&cKhong tim thay id &e" + id
                    + "&c. Dung &e/tb list&c de xem."));
            return;
        }
        sender.sendMessage(Text.parse(prefix() + "&aDa gui &e" + id
                + "&a qua " + (chat ? "chat" : "") + (chat && boss ? " + " : "") + (boss ? "bossbar" : "")));
    }

    private void handleStatus(CommandSender sender) {
        if (!sender.hasPermission("liemannouncer.admin")) {
            sender.sendMessage(Text.parse(prefix() + "&cBan khong co quyen."));
            return;
        }
        AnnouncerConfig cfg = plugin.config();
        sender.sendMessage(Text.parse("&#7FE6E6&l=== LiemAnnouncer ==="));
        sender.sendMessage(Text.parse(" &7Mui gio: &f" + cfg.zone()));
        sender.sendMessage(Text.parse(" &7Chat: " + (cfg.chatEnabled() ? "&abat" : "&ctat")
                + " &8| &7BossBar: " + (cfg.bossBarEnabled() ? "&abat" : "&ctat")));
        sender.sendMessage(Text.parse(" &7Thong bao chat: &e" + cfg.chat().size()
                + " &8| BossBar: &e" + cfg.bossBars().size()));
        sender.sendMessage(Text.parse(" &7Chat dang chay: &f" + plugin.chatEngine().currentId()
                + " &8(con &f" + plugin.chatEngine().remainingSeconds() + "s&8)"));
        sender.sendMessage(Text.parse(" &7Nguoi online: &f" + Bukkit.getOnlinePlayers().size()));
        sender.sendMessage(Text.parse(" &7PlaceholderAPI: "
                + (plugin.placeholders().available() ? "&ada ket noi" : "&cchua co")));
    }

    private void handleList(CommandSender sender) {
        if (!sender.hasPermission("liemannouncer.admin")) {
            sender.sendMessage(Text.parse(prefix() + "&cBan khong co quyen."));
            return;
        }
        AnnouncerConfig cfg = plugin.config();
        sender.sendMessage(Text.parse("&#7FE6E6&l=== Chat ==="));
        cfg.chat().forEach(a -> sender.sendMessage(Text.parse(" &8• &e" + a.id()
                + " &7— " + a.delaySeconds() + "s &8| "
                + (a.canToggle() ? "&aTat duoc" : "&cBat buoc")
                + " &8| &f" + a.schedule().describe())));
        sender.sendMessage(Text.parse("&#7FE6E6&l=== BossBar ==="));
        cfg.bossBars().forEach(b -> sender.sendMessage(Text.parse(" &8• &e" + b.id()
                + " &7— " + b.durationSeconds() + "s &8| "
                + (b.pinned() ? "&6Ghim " : "&7Xoay ")
                + "&8| " + (b.canToggle() ? "&aTat duoc" : "&cBat buoc")
                + " &8| &f" + b.schedule().describe())));
    }

    private String prefix() {
        return plugin.config().prefix();
    }

    private void usage(CommandSender sender) {
        sender.sendMessage(Text.parse(prefix() + "&fLenh thong bao:"));
        sender.sendMessage(Text.parse(" &8• &e/tb toggle [chat|bossbar]"));
        if (sender.hasPermission("liemannouncer.admin")) {
            sender.sendMessage(Text.parse(" &8• &e/tb reload"));
            sender.sendMessage(Text.parse(" &8• &e/tb send <id>"));
            sender.sendMessage(Text.parse(" &8• &e/tb list"));
            sender.sendMessage(Text.parse(" &8• &e/tb status"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(List.of("toggle"));
            if (sender.hasPermission("liemannouncer.admin")) {
                subs.addAll(List.of("reload", "send", "list", "status"));
            }
            for (String s : subs) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("toggle") || args[0].equalsIgnoreCase("on")
                    || args[0].equalsIgnoreCase("off")) {
                for (String s : List.of("chat", "bossbar", "all")) {
                    if (s.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                        out.add(s);
                    }
                }
            } else if (args[0].equalsIgnoreCase("send")) {
                List<String> ids = new ArrayList<>(plugin.config().chatById().keySet());
                ids.addAll(plugin.config().bossBarById().keySet());
                for (String s : ids) {
                    if (s.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                        out.add(s);
                    }
                }
            }
        }
        return out;
    }
}

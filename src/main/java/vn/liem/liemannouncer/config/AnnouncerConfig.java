package vn.liem.liemannouncer.config;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import vn.liem.liemannouncer.model.BossBarAnnouncement;
import vn.liem.liemannouncer.model.ChatAnnouncement;
import vn.liem.liemannouncer.schedule.Schedule;
import vn.liem.liemannouncer.schedule.ScheduleParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/**
 * Doc config.yml (chat + settings) va bossbar.yml (bossbar) thanh doi tuong typed.
 *
 * <p>Toan bo danh sach duoc build trong list cuc bo roi swap vao field
 * {@code volatile} — nho vay {@code /tb reload} khong the lam hong vong lap
 * doc cua thread async dang tinh schedule.</p>
 *
 * <p>BossBar uu tien doc tu bossbar.yml; neu file khong ton tai thi fallback
 * ve section bossbar trong config.yml (giu tuong thich nguoc).</p>
 */
public final class AnnouncerConfig {

    private final JavaPlugin plugin;

    private volatile String prefix = "&f";
    private volatile ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
    private volatile String datePattern = "dd/MM/yyyy HH:mm";
    private volatile boolean chatEnabled = true;
    private volatile boolean bossBarEnabled = true;
    private volatile boolean debug = false;
    private volatile String storageType = "YAML";
    private volatile String sqliteFile = "players.db";
    private volatile int chatIdleDelay = 30;

    private volatile List<ChatAnnouncement> chat = List.of();
    private volatile List<BossBarAnnouncement> bossBars = List.of();

    public AnnouncerConfig(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        ZoneId newZone = parseZone(cfg.getString("timezone", "Asia/Ho_Chi_Minh"));
        String newPattern = cfg.getString("date-format", "dd/MM/yyyy HH:mm");
        String newPrefix = cfg.getString("settings.prefix", cfg.getString("prefix", "&f"));
        boolean newChatEnabled = true;
        boolean newBossEnabled = true;
        boolean newDebug = false;
        String newStorage = "YAML";
        String newSqlite = "players.db";
        int newIdle = 30;

        ConfigurationSection settings = cfg.getConfigurationSection("settings");
        if (settings != null) {
            newChatEnabled = settings.getBoolean("chat-enabled", true);
            newBossEnabled = settings.getBoolean("bossbar-enabled", true);
            newDebug = settings.getBoolean("debug", false);
            ConfigurationSection st = settings.getConfigurationSection("storage");
            if (st != null) {
                newStorage = st.getString("type", "YAML").toUpperCase(Locale.ROOT);
                newSqlite = st.getString("sqlite-file", "players.db");
            }
        }

        ConfigurationSection chatSection = cfg.getConfigurationSection("chat");
        if (chatSection != null) {
            newIdle = Math.max(1, chatSection.getInt("idle-delay", 30));
        }

        // ---- Chat ----
        List<ChatAnnouncement> newChat = new ArrayList<>();
        ConfigurationSection ann = cfg.getConfigurationSection("chat.announcements");
        if (ann != null) {
            for (String id : ann.getKeys(false)) {
                ConfigurationSection s = ann.getConfigurationSection(id);
                if (s == null) {
                    continue;
                }
                List<String> lines = s.getStringList("lines");
                if (lines.isEmpty()) {
                    continue;
                }
                Schedule schedule = ScheduleParser.parse(
                        s.getConfigurationSection("schedule"), newZone, newPattern);
                newChat.add(new ChatAnnouncement(
                        id,
                        s.getBoolean("can-toggle", true),
                        Math.max(1, s.getInt("delay", 10)),
                        List.copyOf(lines),
                        schedule));
            }
        }

        // ---- BossBar: bossbar.yml uu tien ----
        ConfigurationSection bars = loadBossBarSection();
        List<BossBarAnnouncement> newBars = new ArrayList<>();
        if (bars != null) {
            for (String id : bars.getKeys(false)) {
                ConfigurationSection s = bars.getConfigurationSection(id);
                if (s == null) {
                    continue;
                }
                List<String> frames = s.getStringList("frames");
                if (frames.isEmpty()) {
                    String single = s.getString("text");
                    frames = single == null ? List.of() : List.of(single);
                }
                if (frames.isEmpty()) {
                    continue;
                }
                Schedule schedule = ScheduleParser.parse(
                        s.getConfigurationSection("schedule"), newZone, newPattern);
                newBars.add(new BossBarAnnouncement(
                        id,
                        s.getBoolean("can-toggle", true),
                        s.getInt("priority", 0),
                        s.getBoolean("pinned", false),
                        parseColor(s.getString("color", "WHITE")),
                        parseOverlay(s.getString("overlay", "SOLID")),
                        Math.max(1, s.getInt("duration", 10)),
                        (float) s.getDouble("progress", -1.0),
                        Math.max(1, s.getInt("refresh-interval", 3)),
                        s.getString("mode", "frames"),
                        Math.max(4, s.getInt("width", 40)),
                        List.copyOf(frames),
                        schedule));
            }
        }

        // ---- Swap nguyen khoi sau khi build xong ----
        this.zone = newZone;
        this.datePattern = newPattern;
        this.prefix = newPrefix;
        this.chatEnabled = newChatEnabled;
        this.bossBarEnabled = newBossEnabled;
        this.debug = newDebug;
        this.storageType = newStorage;
        this.sqliteFile = newSqlite;
        this.chatIdleDelay = newIdle;
        this.chat = List.copyOf(newChat);
        this.bossBars = List.copyOf(newBars);
    }

    /**
     * Doc section bossbar: uu tien bossbar.yml neu file ton tai, nguoc lai
     * lay tu config.yml. Neu bossbar.yml co nhung rong thi coi nhu khong co
     * bossbar (de admin chu dong tat het bang file rong).
     */
    private ConfigurationSection loadBossBarSection() {
        File file = new File(plugin.getDataFolder(), "bossbar.yml");
        if (file.isFile()) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            try (InputStream def = plugin.getResource("bossbar.yml")) {
                if (def != null) {
                    yaml.setDefaults(YamlConfiguration.loadConfiguration(
                            new InputStreamReader(def, StandardCharsets.UTF_8)));
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING,
                        "Khong doc duoc bossbar.yml mac dinh: " + e.getMessage());
            }
            ConfigurationSection sec = yaml.getConfigurationSection("bossbar.announcements");
            if (sec == null) {
                sec = yaml.getConfigurationSection("announcements");
            }
            return sec;
        }
        return plugin.getConfig().getConfigurationSection("bossbar.announcements");
    }

    private static ZoneId parseZone(String raw) {
        try {
            return ZoneId.of(raw.trim());
        } catch (Exception e) {
            return ZoneId.of("Asia/Ho_Chi_Minh");
        }
    }

    private static BossBar.Color parseColor(String raw) {
        try {
            return BossBar.Color.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return BossBar.Color.WHITE;
        }
    }

    private static BossBar.Overlay parseOverlay(String raw) {
        String key = raw.trim().toUpperCase(Locale.ROOT);
        // Chap nhan ten kieu Bukkit cu (SOLID / SEGMENTED_10) lan Adventure moi
        return switch (key) {
            case "SOLID", "PROGRESS" -> BossBar.Overlay.PROGRESS;
            case "SEGMENTED_6", "NOTCHED_6" -> BossBar.Overlay.NOTCHED_6;
            case "SEGMENTED_10", "NOTCHED_10" -> BossBar.Overlay.NOTCHED_10;
            case "SEGMENTED_12", "NOTCHED_12" -> BossBar.Overlay.NOTCHED_12;
            case "SEGMENTED_20", "NOTCHED_20" -> BossBar.Overlay.NOTCHED_20;
            default -> {
                try {
                    yield BossBar.Overlay.valueOf(key);
                } catch (Exception e) {
                    yield BossBar.Overlay.PROGRESS;
                }
            }
        };
    }

    public Map<String, ChatAnnouncement> chatById() {
        Map<String, ChatAnnouncement> map = new LinkedHashMap<>();
        chat.forEach(a -> map.put(a.id().toLowerCase(Locale.ROOT), a));
        return map;
    }

    public Map<String, BossBarAnnouncement> bossBarById() {
        Map<String, BossBarAnnouncement> map = new LinkedHashMap<>();
        bossBars.forEach(b -> map.put(b.id().toLowerCase(Locale.ROOT), b));
        return map;
    }

    public String prefix() {
        return prefix;
    }

    public ZoneId zone() {
        return zone;
    }

    public String datePattern() {
        return datePattern;
    }

    public boolean chatEnabled() {
        return chatEnabled;
    }

    public boolean bossBarEnabled() {
        return bossBarEnabled;
    }

    public boolean debug() {
        return debug;
    }

    public String storageType() {
        return storageType;
    }

    public String sqliteFile() {
        return sqliteFile;
    }

    public int chatIdleDelay() {
        return chatIdleDelay;
    }

    public List<ChatAnnouncement> chat() {
        return chat;
    }

    public List<BossBarAnnouncement> bossBars() {
        return bossBars;
    }
}

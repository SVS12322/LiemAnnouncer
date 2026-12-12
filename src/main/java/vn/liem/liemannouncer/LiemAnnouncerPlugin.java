package vn.liem.liemannouncer;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import vn.liem.liemannouncer.command.ToggleCommand;
import vn.liem.liemannouncer.config.AnnouncerConfig;
import vn.liem.liemannouncer.engine.BossBarEngine;
import vn.liem.liemannouncer.engine.ChatEngine;
import vn.liem.liemannouncer.engine.ScheduleCache;
import vn.liem.liemannouncer.hook.Placeholders;
import vn.liem.liemannouncer.listener.PlayerListener;
import vn.liem.liemannouncer.storage.SqliteStorage;
import vn.liem.liemannouncer.storage.Storage;
import vn.liem.liemannouncer.storage.YamlStorage;

/**
 * LiemAnnouncer.
 *
 * <p>Chat thong bao chay tuan tu theo danh sach, moi muc co delay rieng.
 * BossBar co animation frame rieng + refresh-interval. Tat ca deu ho tro
 * schedule thoi gian thuc (ngay/thu/gio) theo mui gio cau hinh.</p>
 */
public final class LiemAnnouncerPlugin extends JavaPlugin {

    private AnnouncerConfig config;
    private Storage storage;
    private Placeholders placeholders;
    private ScheduleCache scheduleCache;
    private ChatEngine chatEngine;
    private BossBarEngine bossBarEngine;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // bossbar.yml tach rieng; chi ghi neu chua co de khong de file da sua
        if (!new java.io.File(getDataFolder(), "bossbar.yml").isFile()) {
            saveResource("bossbar.yml", false);
        }

        this.config = new AnnouncerConfig(this);
        this.config.load();

        this.placeholders = new Placeholders();
        this.placeholders.init();

        this.storage = createStorage();
        this.storage.init();

        this.scheduleCache = new ScheduleCache(this, config);
        this.chatEngine = new ChatEngine(this);
        this.bossBarEngine = new BossBarEngine(this);

        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);

        ToggleCommand command = new ToggleCommand(this);
        if (getCommand("thongbao") != null) {
            getCommand("thongbao").setExecutor(command);
            getCommand("thongbao").setTabCompleter(command);
        }

        chatEngine.start();
        bossBarEngine.start();
        scheduleCache.start();

        // Flush YAML dinh ky 5 giay
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (storage instanceof YamlStorage yaml) {
                yaml.flush();
            }
        }, 100L, 100L);

        getLogger().info("LiemAnnouncer da bat. chat=" + config.chat().size()
                + ", bossbar=" + config.bossBars().size()
                + ", tz=" + config.zone()
                + ", storage=" + config.storageType());
    }

    @Override
    public void onDisable() {
        if (chatEngine != null) {
            chatEngine.stop();
        }
        if (bossBarEngine != null) {
            bossBarEngine.stop();
        }
        if (scheduleCache != null) {
            scheduleCache.stop();
        }
        if (storage != null) {
            storage.close();
        }
    }

    private Storage createStorage() {
        String type = config.storageType();
        if ("SQLITE".equalsIgnoreCase(type)) {
            return new SqliteStorage(this, config.sqliteFile());
        }
        return new YamlStorage(this, "players.yml");
    }

    /** Reload toan bo: config, engine, storage. Goi tu /tb reload. */
    public void reloadAll() {
        String oldType = config.storageType();
        config.load();

        if (!oldType.equalsIgnoreCase(config.storageType())) {
            storage.close();
            storage = createStorage();
            storage.init();
        }

        chatEngine.restart();
        bossBarEngine.restart();
        scheduleCache.restart();
        getLogger().info("Da reload. chat=" + config.chat().size()
                + ", bossbar=" + config.bossBars().size());
    }

    public AnnouncerConfig config() {
        return config;
    }

    public Storage storage() {
        return storage;
    }

    public Placeholders placeholders() {
        return placeholders;
    }

    public ScheduleCache scheduleCache() {
        return scheduleCache;
    }

    public ChatEngine chatEngine() {
        return chatEngine;
    }

    public BossBarEngine bossBarEngine() {
        return bossBarEngine;
    }
}

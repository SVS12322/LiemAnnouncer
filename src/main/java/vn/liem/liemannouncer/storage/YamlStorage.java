package vn.liem.liemannouncer.storage;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Luu toggle vao players.yml.
 *
 * <p>Cache trong RAM de doc O(1); ghi file gop 1 lan moi 5 giay hoac khi disable,
 * tranh I/O moi lan nguoi choi bam toggle.</p>
 */
public final class YamlStorage implements Storage {

    private final JavaPlugin plugin;
    private final File file;
    private final ConcurrentHashMap<UUID, Boolean> chatDisabled = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Boolean> bossDisabled = new ConcurrentHashMap<>();
    private volatile boolean dirty = false;

    public YamlStorage(JavaPlugin plugin, String fileName) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), fileName);
    }

    @Override
    public void init() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        var chat = yaml.getConfigurationSection("chat");
        if (chat != null) {
            for (String key : chat.getKeys(false)) {
                try {
                    chatDisabled.put(UUID.fromString(key), chat.getBoolean(key));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        var boss = yaml.getConfigurationSection("bossbar");
        if (boss != null) {
            for (String key : boss.getKeys(false)) {
                try {
                    bossDisabled.put(UUID.fromString(key), boss.getBoolean(key));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    @Override
    public boolean isChatDisabled(UUID uuid) {
        return chatDisabled.getOrDefault(uuid, false);
    }

    @Override
    public boolean isBossBarDisabled(UUID uuid) {
        return bossDisabled.getOrDefault(uuid, false);
    }

    @Override
    public void setChatDisabled(UUID uuid, boolean disabled) {
        chatDisabled.put(uuid, disabled);
        dirty = true;
    }

    @Override
    public void setBossBarDisabled(UUID uuid, boolean disabled) {
        bossDisabled.put(uuid, disabled);
        dirty = true;
    }

    /** Ghi ra dia neu co thay doi. Goi tu task 5 giay + khi disable. */
    public synchronized void flush() {
        if (!dirty) {
            return;
        }
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            chatDisabled.forEach((uuid, v) -> yaml.set("chat." + uuid, v));
            bossDisabled.forEach((uuid, v) -> yaml.set("bossbar." + uuid, v));
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            yaml.save(file);
            dirty = false;
        } catch (IOException e) {
            plugin.getLogger().warning("Khong ghi duoc " + file.getName() + ": " + e.getMessage());
        }
    }

    /** So nguoi choi da co du lieu (dung cho /tb status). */
    public int size() {
        return Math.max(chatDisabled.size(), bossDisabled.size());
    }

    public Map<UUID, Boolean> chatSnapshot() {
        return Map.copyOf(chatDisabled);
    }

    @Override
    public void close() {
        flush();
    }
}

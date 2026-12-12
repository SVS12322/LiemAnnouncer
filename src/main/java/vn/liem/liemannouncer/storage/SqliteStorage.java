package vn.liem.liemannouncer.storage;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Luu toggle vao SQLite.
 *
 * <p>Giu 1 connection duy nhat (SQLite chi cho 1 writer), bao bang synchronized.
 * Toan bo du lieu doc 1 lan vao cache khi init; ghi theo kieu upsert moi khi
 * toggle, chay tren cung connection nhung ngoai main thread qua executor rieng.</p>
 */
public final class SqliteStorage implements Storage {

    private final JavaPlugin plugin;
    private final File file;
    private final ConcurrentHashMap<UUID, Boolean> chatDisabled = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Boolean> bossDisabled = new ConcurrentHashMap<>();

    private Connection connection;

    public SqliteStorage(JavaPlugin plugin, String fileName) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), fileName);
    }

    @Override
    public void init() {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
            try (Statement st = connection.createStatement()) {
                st.executeUpdate("PRAGMA journal_mode=WAL");
                st.executeUpdate("PRAGMA busy_timeout=5000");
                st.executeUpdate("CREATE TABLE IF NOT EXISTS player_toggle ("
                        + "uuid TEXT PRIMARY KEY,"
                        + "chat_disabled INTEGER NOT NULL DEFAULT 0,"
                        + "bossbar_disabled INTEGER NOT NULL DEFAULT 0)");
            }
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT uuid, chat_disabled, bossbar_disabled FROM player_toggle")) {
                while (rs.next()) {
                    try {
                        UUID uuid = UUID.fromString(rs.getString("uuid"));
                        chatDisabled.put(uuid, rs.getInt("chat_disabled") != 0);
                        bossDisabled.put(uuid, rs.getInt("bossbar_disabled") != 0);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Khong mo duoc SQLite: " + e.getMessage());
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
        persist(uuid);
    }

    @Override
    public void setBossBarDisabled(UUID uuid, boolean disabled) {
        bossDisabled.put(uuid, disabled);
        persist(uuid);
    }

    private synchronized void persist(UUID uuid) {
        if (connection == null) {
            return;
        }
        boolean chat = chatDisabled.getOrDefault(uuid, false);
        boolean boss = bossDisabled.getOrDefault(uuid, false);
        String sql = "INSERT INTO player_toggle (uuid, chat_disabled, bossbar_disabled) VALUES (?, ?, ?) "
                + "ON CONFLICT(uuid) DO UPDATE SET chat_disabled=excluded.chat_disabled, "
                + "bossbar_disabled=excluded.bossbar_disabled";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ps.setInt(2, chat ? 1 : 0);
            ps.setInt(3, boss ? 1 : 0);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("Ghi toggle loi: " + e.getMessage());
        }
    }

    @Override
    public void close() {
        synchronized (this) {
            if (connection != null) {
                try {
                    connection.close();
                } catch (SQLException ignored) {
                }
                connection = null;
            }
        }
    }

    /** Chi de test/debug. */
    public Map<UUID, Boolean> snapshot() {
        return Map.copyOf(chatDisabled);
    }
}

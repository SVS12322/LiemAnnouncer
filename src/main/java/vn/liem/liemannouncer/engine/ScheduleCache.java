package vn.liem.liemannouncer.engine;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import vn.liem.liemannouncer.config.AnnouncerConfig;
import vn.liem.liemannouncer.model.BossBarAnnouncement;
import vn.liem.liemannouncer.model.ChatAnnouncement;

/**
 * Danh gia schedule (ngay/thu/gio) tren thread phu, dinh ky 5 giay, roi
 * dua ket qua cho main thread doc qua 2 Set immutable.
 *
 * <p>Main thread khong bao gio goi {@code LocalDateTime.now()} hay so sanh
 * thoi gian trong luc dang tick — chi doc 1 Set da tinh san. Do la phan
 * "async" that su co y nghia: phan nang (tinh lich) tach khoi tick.</p>
 *
 * <p>Vi sao khong gui chat/bossbar async: Bukkit API (sendMessage,
 * showBossBar) phai chay tren main thread. Gui tu async se gay loi
 * "Asynchronous player access". Nen: tinh lich async, gui dong bo.</p>
 */
public final class ScheduleCache {

    private final JavaPlugin plugin;
    private final AnnouncerConfig config;

    private final AtomicReference<Set<String>> activeChat = new AtomicReference<>(Set.of());
    private final AtomicReference<Set<String>> activeBoss = new AtomicReference<>(Set.of());

    private BukkitTask task;

    public ScheduleCache(JavaPlugin plugin, AnnouncerConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void start() {
        stop();
        refresh(); // tinh ngay lan dau, dong bo, de engine co du lieu truoc tick dau
        this.task = Bukkit.getScheduler().runTaskTimerAsynchronously(
                plugin, this::refresh, 100L, 100L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public void restart() {
        start();
    }

    /** Chay tren thread phu. Khong dung Bukkit API nao ngoai config da doc san. */
    public void refresh() {
        Instant now = Instant.now();

        List<ChatAnnouncement> chat = config.chat();
        Set<String> chatIds = new HashSet<>(Math.max(4, chat.size() * 2));
        for (ChatAnnouncement a : chat) {
            if (a.schedule().isActive(now)) {
                chatIds.add(a.id());
            }
        }
        activeChat.set(Set.copyOf(chatIds));

        List<BossBarAnnouncement> bars = config.bossBars();
        Set<String> bossIds = new HashSet<>(Math.max(4, bars.size() * 2));
        for (BossBarAnnouncement b : bars) {
            if (b.schedule().isActive(now)) {
                bossIds.add(b.id());
            }
        }
        activeBoss.set(Set.copyOf(bossIds));
    }

    public boolean chatActive(String id) {
        return activeChat.get().contains(id);
    }

    public boolean bossActive(String id) {
        return activeBoss.get().contains(id);
    }

    public Set<String> activeChatSnapshot() {
        return activeChat.get();
    }

    public Set<String> activeBossSnapshot() {
        return activeBoss.get();
    }
}

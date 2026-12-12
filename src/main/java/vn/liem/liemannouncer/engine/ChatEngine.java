package vn.liem.liemannouncer.engine;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import vn.liem.liemannouncer.LiemAnnouncerPlugin;
import vn.liem.liemannouncer.config.AnnouncerConfig;
import vn.liem.liemannouncer.model.ChatAnnouncement;
import vn.liem.liemannouncer.util.Text;

import java.util.List;

/**
 * Chuoi thong bao chat tuan tu.
 *
 * <p>Moi giay kiem tra 1 lan. Khi het {@code delay} cua muc hien tai, tim muc
 * ke tiep trong danh sach ma DANG HOP LE (theo {@link ScheduleCache} da tinh
 * truoc tren thread phu) — muc khong hop le bi bo qua ngay, khong chen vao
 * chu ky. Het danh sach quay lai dau. Neu khong con muc nao hop le, nghi
 * {@code idle-delay} giay roi thu lai.</p>
 */
public final class ChatEngine {

    private final LiemAnnouncerPlugin plugin;
    private final JavaPlugin javaPlugin;
    private BukkitTask task;

    private int cursor = 0;
    private int remainingSeconds = 0;
    private boolean idle = false;
    private int idleTicks = 0;
    private String lastSentId = "-";

    public ChatEngine(LiemAnnouncerPlugin plugin) {
        this.plugin = plugin;
        this.javaPlugin = plugin;
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(javaPlugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        cursor = 0;
        remainingSeconds = 0;
        idle = false;
        idleTicks = 0;
        lastSentId = "-";
    }

    public void restart() {
        stop();
        start();
    }

    private void tick() {
        AnnouncerConfig cfg = plugin.config();
        if (!cfg.chatEnabled()) {
            return;
        }
        List<ChatAnnouncement> list = cfg.chat();
        if (list.isEmpty()) {
            return;
        }

        if (idle) {
            idleTicks++;
            if (idleTicks < cfg.chatIdleDelay()) {
                return;
            }
            idle = false;
            idleTicks = 0;
        }

        if (remainingSeconds > 0) {
            remainingSeconds--;
            if (remainingSeconds > 0) {
                return;
            }
        }

        ChatAnnouncement next = findNextActive(list);
        if (next == null) {
            idle = true;
            idleTicks = 0;
            if (cfg.debug()) {
                plugin.getLogger().info("[Chat] Khong co thong bao hop le - nghi "
                        + cfg.chatIdleDelay() + "s");
            }
            return;
        }
        send(next, cfg);
        lastSentId = next.id();
        remainingSeconds = next.delaySeconds();
    }

    /** Quet toi da list.size() lan de khong treo khi tat ca deu khong hop le. */
    private ChatAnnouncement findNextActive(List<ChatAnnouncement> list) {
        int size = list.size();
        for (int step = 0; step < size; step++) {
            int idx = (cursor + step) % size;
            ChatAnnouncement candidate = list.get(idx);
            if (plugin.scheduleCache().chatActive(candidate.id())) {
                cursor = (idx + 1) % size;
                return candidate;
            }
        }
        return null;
    }

    private void send(ChatAnnouncement ann, AnnouncerConfig cfg) {
        boolean special = ann.isSpecial();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!special && plugin.storage().isChatDisabled(player.getUniqueId())
                    && !player.hasPermission("liemannouncer.bypass")) {
                continue;
            }
            for (String raw : ann.lines()) {
                String resolved = plugin.placeholders().apply(player, resolvePrefix(raw, cfg));
                player.sendMessage(Text.parse(resolved));
            }
        }
        if (cfg.debug()) {
            plugin.getLogger().info("[Chat] Hien '" + ann.id() + "' (" + ann.delaySeconds() + "s)");
        }
    }

    private String resolvePrefix(String line, AnnouncerConfig cfg) {
        if (line.contains("%prefix%")) {
            return line.replace("%prefix%", cfg.prefix());
        }
        return line;
    }

    /** Gui ngay 1 thong bao theo id — dung cho /tb send. Bo qua schedule va toggle. */
    public boolean sendNow(String id) {
        AnnouncerConfig cfg = plugin.config();
        ChatAnnouncement ann = cfg.chatById().get(id.toLowerCase(java.util.Locale.ROOT));
        if (ann == null) {
            return false;
        }
        send(ann, cfg);
        return true;
    }

    public int remainingSeconds() {
        return remainingSeconds;
    }

    public String currentId() {
        return lastSentId;
    }
}

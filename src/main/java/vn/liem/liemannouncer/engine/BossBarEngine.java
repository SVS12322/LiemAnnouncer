package vn.liem.liemannouncer.engine;

import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import vn.liem.liemannouncer.LiemAnnouncerPlugin;
import vn.liem.liemannouncer.config.AnnouncerConfig;
import vn.liem.liemannouncer.model.BossBarAnnouncement;
import vn.liem.liemannouncer.util.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * BossBar co animation.
 *
 * <p>Moi nguoi choi giu 1 BossBar rieng nen toggle doc lap hoan toan. Engine
 * tick moi tick (20 lan/giay) nhung moi bossbar chi cap nhat frame theo
 * refresh-interval cua chinh no, nen chi phi thuc te rat thap.</p>
 *
 * <p>Thu tu uu tien khi chon bar cho nguoi choi:
 * <ol>
 *   <li>Bar {@code pinned} co priority cao nhat ma nguoi choi duoc thay.</li>
 *   <li>Bar xoay vong — chon theo con tro toan cuc, moi bar giu dung
 *       {@code duration} giay cua no.</li>
 * </ol>
 * Bar {@code can-toggle:false} luon duoc hien, ke ca khi nguoi choi da tat bossbar.</p>
 */
public final class BossBarEngine {

    private final LiemAnnouncerPlugin plugin;
    private final JavaPlugin javaPlugin;
    private BukkitTask task;

    private final Map<UUID, State> states = new HashMap<>();

    /** Con tro + so tick con lai cua bar xoay vong (dung chung moi nguoi). */
    private int rotateCursor = 0;
    private int rotateTicksLeft = 0;

    public BossBarEngine(LiemAnnouncerPlugin plugin) {
        this.plugin = plugin;
        this.javaPlugin = plugin;
    }

    private static final class State {
        BossBar bar;
        String annId;
        int frameIndex;
        int tickAccum;
        int ticksLeft;

        void clear(Player player) {
            if (bar != null) {
                player.hideBossBar(bar);
            }
            bar = null;
            annId = null;
            frameIndex = 0;
            tickAccum = 0;
            ticksLeft = 0;
        }
    }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(javaPlugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            State s = states.get(p.getUniqueId());
            if (s != null) {
                s.clear(p);
            }
        }
        states.clear();
        rotateCursor = 0;
        rotateTicksLeft = 0;
    }

    public void restart() {
        stop();
        start();
    }

    public void forget(Player player) {
        State s = states.remove(player.getUniqueId());
        if (s != null) {
            s.clear(player);
        }
    }

    public void prime(Player player) {
        states.computeIfAbsent(player.getUniqueId(), k -> new State());
    }

    private void tick() {
        AnnouncerConfig cfg = plugin.config();

        if (!cfg.bossBarEnabled()) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                State s = states.get(p.getUniqueId());
                if (s != null) {
                    s.clear(p);
                }
            }
            return;
        }

        // --- Phan loai bar theo schedule da tinh truoc (async) ---
        List<BossBarAnnouncement> pinned = new ArrayList<>();
        List<BossBarAnnouncement> rotating = new ArrayList<>();
        for (BossBarAnnouncement b : cfg.bossBars()) {
            if (!plugin.scheduleCache().bossActive(b.id())) {
                continue;
            }
            (b.pinned() ? pinned : rotating).add(b);
        }
        pinned.sort(Comparator.comparingInt(BossBarAnnouncement::priority).reversed());

        // --- Con tro xoay vong ---
        if (rotating.isEmpty()) {
            rotateCursor = 0;
            rotateTicksLeft = 0;
        } else {
            if (rotateCursor >= rotating.size()) {
                rotateCursor = 0;
            }
            if (rotateTicksLeft <= 0) {
                rotateCursor = (rotateCursor + 1) % rotating.size();
                rotateTicksLeft = rotating.get(rotateCursor).durationSeconds() * 20;
            }
            rotateTicksLeft--;
        }
        BossBarAnnouncement rotatingCurrent =
                rotating.isEmpty() ? null : rotating.get(rotateCursor);

        // --- Cap nhat tung nguoi ---
        for (Player player : Bukkit.getOnlinePlayers()) {
            State state = states.computeIfAbsent(player.getUniqueId(), k -> new State());
            boolean blocked = plugin.storage().isBossBarDisabled(player.getUniqueId())
                    && !player.hasPermission("liemannouncer.bypass");

            BossBarAnnouncement chosen = pick(pinned, rotatingCurrent, blocked);
            if (chosen == null) {
                state.clear(player);
                continue;
            }

            if (state.bar == null || !chosen.id().equals(state.annId)) {
                state.clear(player);
                state.bar = BossBar.bossBar(
                        Text.parse(render(player, chosen, 0)),
                        initialProgress(chosen),
                        chosen.color(),
                        chosen.overlay());
                state.annId = chosen.id();
                state.frameIndex = 0;
                state.tickAccum = 0;
                state.ticksLeft = chosen.durationSeconds() * 20;
                player.showBossBar(state.bar);
            }

            if (state.ticksLeft > 0) {
                state.ticksLeft--;
            }
            state.tickAccum++;

            if (state.tickAccum >= Math.max(1, chosen.refreshIntervalTicks())) {
                state.tickAccum = 0;
                state.frameIndex++;
                state.bar.name(Text.parse(render(player, chosen, state.frameIndex)));
                state.bar.progress(progress(chosen, state));
            }

            // Bar xoay vong het duration -> an, tick sau se chon bar ke tiep
            if (!chosen.pinned() && state.ticksLeft <= 0) {
                state.clear(player);
            }
        }
    }

    private BossBarAnnouncement pick(List<BossBarAnnouncement> pinned,
                                     BossBarAnnouncement rotating,
                                     boolean blocked) {
        for (BossBarAnnouncement b : pinned) {
            if (b.isSpecial() || !blocked) {
                return b;
            }
        }
        if (rotating != null && (rotating.isSpecial() || !blocked)) {
            return rotating;
        }
        return null;
    }

    private String render(Player player, BossBarAnnouncement b, int frameIndex) {
        List<String> frames = b.frames();
        String raw = frames.get(Math.floorMod(frameIndex, frames.size()));
        String text = plugin.placeholders().apply(player, raw);
        return b.isMarquee() ? marquee(text, b, frameIndex) : text;
    }

    /**
     * Cat cua so chu chay. Cong thuc offset tach roi khoi frameIndex de chu
     * chay deu theo refresh-interval, khong phu thuoc so frame.
     */
    private String marquee(String text, BossBarAnnouncement b, int frameIndex) {
        String plain = Text.strip(text);
        int width = Math.max(4, b.width());
        if (plain.length() <= width) {
            return text;
        }
        int gap = 3;
        String padded = plain + " ".repeat(gap);
        int offset = Math.floorMod(frameIndex * Math.max(1, b.refreshIntervalTicks()),
                padded.length());
        StringBuilder window = new StringBuilder();
        while (window.length() < offset + width) {
            window.append(padded);
        }
        String slice = window.substring(offset, offset + width);
        return prefixColor(text) + slice;
    }

    private static String prefixColor(String raw) {
        int i = 0;
        StringBuilder sb = new StringBuilder();
        while (i < raw.length()) {
            if (raw.charAt(i) == '&' && i + 1 < raw.length()) {
                char c = Character.toLowerCase(raw.charAt(i + 1));
                if ("0123456789abcdefklmnor".indexOf(c) >= 0) {
                    sb.append(raw, i, i + 2);
                    i += 2;
                    continue;
                }
                if (c == '#' && i + 7 < raw.length()) {
                    sb.append(raw, i, i + 8);
                    i += 8;
                    continue;
                }
            }
            break;
        }
        return sb.toString();
    }

    private float initialProgress(BossBarAnnouncement b) {
        if (!b.countsDown()) {
            return 1.0f;
        }
        return b.progress() <= 0f ? 1.0f : Math.min(1f, b.progress());
    }

    private float progress(BossBarAnnouncement b, State state) {
        if (!b.countsDown()) {
            return 1.0f;
        }
        int total = Math.max(1, b.durationSeconds() * 20);
        float ratio = Math.max(0f, Math.min(1f, state.ticksLeft / (float) total));
        return initialProgress(b) * ratio;
    }

    /** Gui ngay 1 bossbar theo id — dung cho /tb send. */
    public boolean sendNow(String id) {
        BossBarAnnouncement b = plugin.config().bossBarById()
                .get(id.toLowerCase(java.util.Locale.ROOT));
        if (b == null) {
            return false;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!b.isSpecial() && plugin.storage().isBossBarDisabled(player.getUniqueId())
                    && !player.hasPermission("liemannouncer.bypass")) {
                continue;
            }
            BossBar bar = BossBar.bossBar(
                    Text.parse(render(player, b, 0)),
                    initialProgress(b),
                    b.color(),
                    b.overlay());
            player.showBossBar(bar);
            Bukkit.getScheduler().runTaskLater(javaPlugin,
                    () -> player.hideBossBar(bar),
                    Math.max(20L, b.durationSeconds() * 20L));
        }
        return true;
    }

    public int tracked() {
        return states.size();
    }
}

package vn.liem.liemannouncer.model;

import net.kyori.adventure.bossbar.BossBar;
import vn.liem.liemannouncer.schedule.Schedule;

import java.util.List;

/**
 * Mot bossbar co animation.
 *
 * <p>{@code progress} = -1 → thanh day khong dem nguoc; nếu > 0 thì
 * tiến độ giảm dần trong {@code durationSeconds} giây.</p>
 *
 * <p>{@code mode} = "marquee" → chữ chạy ngang trong cửa sổ {@code width} ký tự,
 * ngược lại là "frames" → mỗi lần refresh lấy frame kế tiếp.</p>
 */
public record BossBarAnnouncement(
        String id,
        boolean canToggle,
        int priority,
        boolean pinned,
        BossBar.Color color,
        BossBar.Overlay overlay,
        int durationSeconds,
        float progress,
        int refreshIntervalTicks,
        String mode,
        int width,
        List<String> frames,
        Schedule schedule
) {
    /** true neu la bossbar bat buoc (nguoi choi khong tat duoc). */
    public boolean isSpecial() {
        return !canToggle;
    }

    public boolean isMarquee() {
        return "marquee".equalsIgnoreCase(mode);
    }

    /** -1 hoac 0 = khong dem nguoc. */
    public boolean countsDown() {
        return progress >= 0f;
    }
}

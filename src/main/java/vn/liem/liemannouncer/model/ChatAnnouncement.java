package vn.liem.liemannouncer.model;

import vn.liem.liemannouncer.schedule.Schedule;

import java.util.List;

/**
 * Mot thong bao chat.
 *
 * <p>{@code delay} la so giay hien thi cua RIENG muc nay truoc khi chuyen
 * sang muc tiep theo trong chuoi. {@code canToggle=false} la thong bao su kien
 * — nguoi choi khong tat duoc.</p>
 */
public record ChatAnnouncement(
        String id,
        boolean canToggle,
        int delaySeconds,
        List<String> lines,
        Schedule schedule
) {
    public boolean isSpecial() {
        return !canToggle;
    }
}

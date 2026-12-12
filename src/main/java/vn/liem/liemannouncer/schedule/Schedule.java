package vn.liem.liemannouncer.schedule;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.Set;

/**
 * Dieu kien thoi gian cua 1 thong bao.
 *
 * Ho tro dong thoi:
 *  - day-of-month: "1-30", "15", "1,15,30"
 *  - start / end: 'dd/MM/yyyy HH:mm'
 *  - day-of-week: [SATURDAY, SUNDAY]
 *  - time-window: "19:00-22:00" (co the qua nua dem: "22:00-02:00")
 *
 * Tat ca tinh theo ZoneId cau hinh trong config (mac dinh Asia/Ho_Chi_Minh).
 * Bo trong tat ca = luon hop le.
 */
public final class Schedule {

    private final ZoneId zone;
    private final java.util.Set<Integer> daysOfMonth = new java.util.HashSet<>();
    private final Set<DayOfWeek> daysOfWeek = EnumSet.noneOf(DayOfWeek.class);
    private LocalDateTime start;
    private LocalDateTime end;
    private LocalTime windowStart;
    private LocalTime windowEnd;

    private final DateTimeFormatter fmt;

    public Schedule(ZoneId zone, String datePattern) {
        this.zone = zone;
        this.fmt = DateTimeFormatter.ofPattern(datePattern);
    }

    public Schedule dayOfMonth(String raw) {
        if (raw == null || raw.isBlank()) {
            return this;
        }
        for (String part : raw.split(",")) {
            String p = part.trim();
            if (p.isEmpty()) {
                continue;
            }
            int dash = p.indexOf('-');
            if (dash > 0) {
                try {
                    int a = Integer.parseInt(p.substring(0, dash).trim());
                    int b = Integer.parseInt(p.substring(dash + 1).trim());
                    for (int d = Math.min(a, b); d <= Math.max(a, b); d++) {
                        if (d >= 1 && d <= 31) {
                            daysOfMonth.add(d);
                        }
                    }
                } catch (NumberFormatException ignored) {
                }
            } else {
                try {
                    int d = Integer.parseInt(p);
                    if (d >= 1 && d <= 31) {
                        daysOfMonth.add(d);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return this;
    }

    public Schedule dayOfWeek(java.util.List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return this;
        }
        for (String s : raw) {
            try {
                daysOfWeek.add(DayOfWeek.valueOf(s.trim().toUpperCase()));
            } catch (Exception ignored) {
            }
        }
        return this;
    }

    public Schedule range(String startRaw, String endRaw) {
        this.start = parseDateTime(startRaw);
        this.end = parseDateTime(endRaw);
        return this;
    }

    public Schedule timeWindow(String raw) {
        if (raw == null || raw.isBlank()) {
            return this;
        }
        String[] parts = raw.split("-");
        if (parts.length != 2) {
            return this;
        }
        windowStart = parseTime(parts[0]);
        windowEnd = parseTime(parts[1]);
        return this;
    }

    private LocalDateTime parseDateTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(raw.trim(), fmt);
        } catch (Exception e) {
            return null;
        }
    }

    private LocalTime parseTime(String raw) {
        try {
            String s = raw.trim();
            if (s.length() == 4 && s.charAt(1) == ':') {
                s = "0" + s;
            }
            return LocalTime.parse(s);
        } catch (Exception e) {
            return null;
        }
    }

    /** true neu thong bao duoc phep hien tai thoi diem nay. */
    public boolean isActive() {
        return isActive(LocalDateTime.now(zone));
    }

    public boolean isActive(Instant instant) {
        return isActive(LocalDateTime.ofInstant(instant, zone));
    }

    public boolean isActive(LocalDateTime now) {
        // 1. Khoang ngay tuyet doi
        if (start != null && now.isBefore(start)) {
            return false;
        }
        if (end != null && now.isAfter(end)) {
            return false;
        }

        // 2. Ngay trong thang
        if (!daysOfMonth.isEmpty()) {
            if (!daysOfMonth.contains(now.getDayOfMonth())) {
                return false;
            }
        }

        // 3. Thu trong tuan
        if (!daysOfWeek.isEmpty()) {
            if (!daysOfWeek.contains(now.getDayOfWeek())) {
                return false;
            }
        }

        // 4. Khung gio
        if (windowStart != null && windowEnd != null) {
            LocalTime t = now.toLocalTime();
            if (windowStart.equals(windowEnd)) {
                return true;
            }
            if (windowStart.isBefore(windowEnd)) {
                // Trong ngay: 19:00 - 22:00
                return !t.isBefore(windowStart) && !t.isAfter(windowEnd);
            }
            // Qua nua dem: 22:00 - 02:00
            return !t.isBefore(windowStart) || !t.isAfter(windowEnd);
        }
        return true;
    }

    /** Mo ta ngan de hien trong /tb list. */
    public String describe() {
        java.util.List<String> parts = new java.util.ArrayList<>();
        if (start != null || end != null) {
            parts.add("ngày " + (start == null ? "?" : start.format(fmt))
                    + " → " + (end == null ? "?" : end.format(fmt)));
        }
        if (!daysOfMonth.isEmpty()) {
            parts.add("ngày tháng " + daysOfMonth);
        }
        if (!daysOfWeek.isEmpty()) {
            parts.add("thứ " + daysOfWeek);
        }
        if (windowStart != null) {
            parts.add("giờ " + windowStart + "–" + windowEnd);
        }
        return parts.isEmpty() ? "mọi lúc" : String.join(", ", parts);
    }

    public LocalDate today() {
        return LocalDate.now(zone);
    }

    public ZoneId zone() {
        return zone;
    }
}

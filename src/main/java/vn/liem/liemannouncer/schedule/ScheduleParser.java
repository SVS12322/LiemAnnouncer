package vn.liem.liemannouncer.schedule;

import org.bukkit.configuration.ConfigurationSection;

import java.time.ZoneId;

/** Doc ConfigurationSection -> Schedule. */
public final class ScheduleParser {

    private ScheduleParser() {
    }

    public static Schedule parse(ConfigurationSection section, ZoneId zone, String datePattern) {
        Schedule schedule = new Schedule(zone, datePattern);
        if (section == null) {
            return schedule;
        }
        Object dom = section.get("day-of-month");
        if (dom != null) {
            schedule.dayOfMonth(String.valueOf(dom));
        }
        schedule.range(section.getString("start"), section.getString("end"));
        schedule.dayOfWeek(section.getStringList("day-of-week"));
        schedule.timeWindow(section.getString("time-window"));
        return schedule;
    }
}

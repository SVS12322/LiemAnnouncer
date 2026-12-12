package vn.liem.liemannouncer.hook;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Boc PlaceholderAPI — khong hard-depend. */
public final class Placeholders {

    private boolean available;

    public void init() {
        available = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
    }

    public boolean available() {
        return available;
    }

    /** Thay %placeholder% neu PAPI co mat, nguoc lai tra nguyen chuoi. */
    public String apply(Player player, String raw) {
        if (raw == null || raw.isEmpty()) {
            return raw;
        }
        if (player == null || !available || raw.indexOf('%') < 0) {
            return raw;
        }
        try {
            return PlaceholderAPI.setPlaceholders(player, raw);
        } catch (Throwable t) {
            return raw;
        }
    }
}

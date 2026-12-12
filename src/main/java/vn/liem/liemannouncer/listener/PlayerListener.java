package vn.liem.liemannouncer.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import vn.liem.liemannouncer.LiemAnnouncerPlugin;

/**
 * Prime/xoa state bossbar khi join/quit.
 *
 * Prime co delay 5 tick de client da nhan packet join xong, tranh
 * bossbar bi client bo qua.
 */
public final class PlayerListener implements Listener {

    private final LiemAnnouncerPlugin plugin;

    public PlayerListener(LiemAnnouncerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> {
                    if (event.getPlayer().isOnline()) {
                        plugin.bossBarEngine().prime(event.getPlayer());
                    }
                }, 5L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.bossBarEngine().forget(event.getPlayer());
    }
}

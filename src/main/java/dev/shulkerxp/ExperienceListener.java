package dev.shulkerxp;

import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;

public final class ExperienceListener implements Listener {

    private final ShulkerXPPlugin plugin;

    private final boolean instantOnKill;
    private final boolean absorbOrbs;
    private final double radius;
    private final long interval;
    private final boolean mending;

    public ExperienceListener(ShulkerXPPlugin plugin) {
        this.plugin = plugin;
        var cfg = plugin.getConfig();
        this.instantOnKill = cfg.getBoolean("xp.instant-on-kill", true);
        this.absorbOrbs = cfg.getBoolean("xp.absorb-orbs", true);
        this.radius = cfg.getDouble("xp.absorb-radius", 10.0);
        this.interval = Math.max(1, cfg.getLong("xp.absorb-interval-ticks", 2));
        this.mending = cfg.getBoolean("xp.apply-mending", true);
    }

    public void register() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        if (absorbOrbs) {
            plugin.getServer().getScheduler().runTaskTimer(plugin, this::absorbTick, 20L, interval);
        }
    }

    /** Опыт с убитого игроком моба сразу идёт игроку. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent e) {
        if (!instantOnKill) return;
        if (e.getEntity() instanceof Player) return;

        Player killer = e.getEntity().getKiller();
        if (killer == null) return;

        int xp = e.getDroppedExp();
        if (xp <= 0) return;

        e.setDroppedExp(0);
        killer.giveExp(xp, mending);
        killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.1f, 1f);
    }

    /** Мгновенно забирает все шарики опыта рядом с игроком. */
    private void absorbTick() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR) continue;

            int total = 0;
            for (ExperienceOrb orb : p.getWorld().getNearbyEntitiesByType(
                    ExperienceOrb.class, p.getLocation(), radius)) {
                // Шарики могут быть слиты в стопку: итого = значение * количество
                total += orb.getExperience() * Math.max(1, orb.getCount());
                orb.remove();
            }

            if (total > 0) {
                p.giveExp(total, mending);
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.1f, 1f);
            }
        }
    }
}

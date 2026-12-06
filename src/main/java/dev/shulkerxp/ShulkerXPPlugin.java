package dev.shulkerxp;

import org.bukkit.plugin.java.JavaPlugin;

public final class ShulkerXPPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        saveDefaultConfig();

        if (getConfig().getBoolean("portable-shulker.enabled", true)) {
            getServer().getPluginManager().registerEvents(new PortableShulkerListener(), this);
        }
        new ExperienceListener(this).register();

        getLogger().info("ShulkerXP enabled.");
    }
}

package it.bitrule.paper.guice.service;

import lombok.NonNull;
import org.bukkit.plugin.java.JavaPlugin;

public interface RegistrationService {

    /**
     * This method is called when the plugin enables this service.
     * Services should perform their initialization logic here.
     * @param plugin the main plugin instance
     */
    void enable(final @NonNull JavaPlugin plugin);
}
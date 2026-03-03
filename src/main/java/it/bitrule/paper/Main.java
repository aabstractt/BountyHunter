package it.bitrule.paper;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.google.inject.Key;
import com.google.inject.TypeLiteral;
import it.bitrule.paper.guice.MainModule;
import it.bitrule.paper.guice.service.RegistrationService;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

public final class Main extends JavaPlugin {

    private @Nullable Injector injector = null;
    private boolean successfullyLoaded = false;

    @Override
    public void onEnable() {
        this.saveDefaultConfig();

        this.injector = Guice.createInjector(new MainModule(this));

        final Set<RegistrationService> registrationServices = this.injector.getInstance(Key.get(new TypeLiteral<>() {}));
        if (registrationServices == null) {
            throw new IllegalStateException("Cannot retrieve Guice services from the injector");
        }

        this.getComponentLogger().info("[Injector] Enabling {} services", registrationServices.size());

        int failureCount = 0;
        for (final RegistrationService registrationService : registrationServices) {
            try {
                registrationService.enable(this);
            } catch (final Exception ex) {
                this.getComponentLogger().error(
                        "[Injection] Failed to enable service {}: {}",
                        registrationService.getClass().getName(),
                        ex.getMessage(),
                        ex
                );
                failureCount++;
            }
        }

        this.getComponentLogger().info(
                "[Injection] Successfully enabled {} services. Failed to enable {} services",
                registrationServices.size() - failureCount,
                failureCount
        );

        this.successfullyLoaded = true;
    }

    @Override
    public void onDisable() {
        if (!this.successfullyLoaded) {
            this.getComponentLogger().warn("dVaults was disabled without being successfully loaded");
            return;
        }

        try {
            this.disable();
        } catch (final Exception ex) {
            this.getComponentLogger().error("An error occurred while trying to disable 'dVaults' plugin", ex);
        }
    }

    private void disable() {
        if (this.injector == null) {
            throw new IllegalStateException("Trying to disable the plugin while the injector is null");
        }

        final DrainScheduledRemovalUseCase drainScheduledRemovalUseCase = this.injector.getInstance(DrainScheduledRemovalUseCase.class);
        if (drainScheduledRemovalUseCase == null) {
            throw new IllegalStateException("Could not retrieve the drain scheduled removal use case from the injector");
        }

        drainScheduledRemovalUseCase.execute(true);
    }
}
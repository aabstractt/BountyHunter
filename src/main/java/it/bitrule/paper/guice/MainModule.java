package it.bitrule.paper.guice;

import com.google.inject.AbstractModule;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.bukkit.plugin.java.JavaPlugin;

@RequiredArgsConstructor
public final class MainModule extends AbstractModule {

    private final @NonNull JavaPlugin owner;

    @Override
    protected void configure() {}
}
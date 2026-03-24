package it.bitrule.bountyhunter.command;

import dev.triumphteam.gui.builder.item.ItemBuilder;
import dev.triumphteam.gui.guis.Gui;
import dev.triumphteam.gui.guis.PaginatedGui;
import it.bitrule.bountyhunter.i18n;
import it.bitrule.bountyhunter.shared.components.BountyEntry;
import it.bitrule.bountyhunter.shared.registry.BountiesRegistry;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import revxrsal.commands.annotation.CommandPlaceholder;
import revxrsal.commands.annotation.CommandPriority;
import revxrsal.commands.orphan.OrphanCommand;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@RequiredArgsConstructor
public final class BountiesCommand implements OrphanCommand {

    private final @NonNull BountiesRegistry bountiesRegistry;
    private final @NonNull JavaPlugin owner;

    @CommandPlaceholder @CommandPriority.Low
    public void execute(final @NonNull Player sender) {
        final PaginatedGui gui = Gui.paginated()
                .title(i18n.GUI_TITLE.build(0, 0))
                .rows(6)
                .pageSize(5 * 9)
                .disableAllInteractions()
                .create();

        final Runnable onOpen = () -> {
            gui.updateTitle(i18n.GUI_TITLE.build(1, gui.getPagesNum()));

            Bukkit.getGlobalRegionScheduler().run(
                    this.owner,
                    ignored -> gui.open(sender)
            );
        };

        final Collection<Map.Entry<UUID, BountyEntry>> entries = this.bountiesRegistry.entriesOrdered();

        final AtomicInteger offlinePlayers = new AtomicInteger(entries.size());
        for (final Map.Entry<UUID, BountyEntry> mapEntry : entries) {
            final BountyEntry entry = mapEntry.getValue();

            // Retrieve the OfflinePlayer asynchronously to prevent
            // blocking the main thread if the player is offline or isn't
            // cached on the offline entries
            Bukkit.getAsyncScheduler().runNow(
                    this.owner,
                    ignored -> {
                        gui.addItem(ItemBuilder.skull()
                                .owner(Bukkit.getOfflinePlayer(mapEntry.getKey()))
                                .name(i18n.GUI_ENTRY_DISPLAY_NAME.build(entry.getName()))
                                .lore(i18n.GUI_ENTRY_LORE.buildMany(entry.getTotalReward()))
                                .asGuiItem()
                        );

                        System.out.println("Decrementing " + (offlinePlayers.get() - 1));
                        if (offlinePlayers.decrementAndGet() > 0) return;

                        onOpen.run();
                    }
            );
        }

        if (!entries.isEmpty()) return;

        onOpen.run();
    }
}
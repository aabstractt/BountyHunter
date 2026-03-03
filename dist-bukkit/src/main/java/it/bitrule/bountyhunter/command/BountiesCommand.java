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
import revxrsal.commands.annotation.CommandPlaceholder;
import revxrsal.commands.orphan.OrphanCommand;

import java.util.Map;
import java.util.UUID;

@RequiredArgsConstructor
public final class BountiesCommand implements OrphanCommand {

    private final @NonNull BountiesRegistry bountiesRegistry;

    @CommandPlaceholder
    public void execute(final @NonNull Player sender) {
        final PaginatedGui gui = Gui.paginated()
                .title(i18n.GUI_TITLE.build(0, 0))
                .rows(6)
                .disableAllInteractions()
                .create();

        for (final Map.Entry<UUID, BountyEntry> mapEntry : this.bountiesRegistry.entriesOrdered()) {
            final BountyEntry entry = mapEntry.getValue();
            gui.addItem(ItemBuilder.skull()
                    .owner(Bukkit.getOfflinePlayer(mapEntry.getKey()))
                    .name(i18n.GUI_ENTRY_DISPLAY_NAME.build(entry.getName()))
                    .lore(i18n.GUI_ENTRY_LORE.buildMany(entry.getTotalReward()))
                    .asGuiItem()
            );
        }

        gui.updateTitle(i18n.GUI_TITLE.build(1, gui.getPagesNum()));
        gui.open(sender);
    }
}
package it.bitrule.bountyhunter.listener;

import it.bitrule.bountyhunter.shared.components.BountyEntry;
import it.bitrule.bountyhunter.shared.registry.BountiesRegistry;
import it.bitrule.moonrise.event.IdentityLogInEvent;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

@RequiredArgsConstructor
public final class IdentityLogInListener implements Listener {

    private final @NonNull BountiesRegistry bountiesRegistry;

    @EventHandler
    public void onIdentityLogInEvent(final @NonNull IdentityLogInEvent ev) {
        // TODO: Update the contributions of the joining identity
        // this to keep updated the contributor names
        // but we need to keep track the contributions of the
        // players... Maybe fetch this when the player loads their identity

        final BountyEntry entry = this.bountiesRegistry.findById(ev.getId());
        if (entry == null) return;

        entry.setName(ev.getName());
    }
}
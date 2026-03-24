package it.bitrule.bountyhunter.listener;

import it.bitrule.bountyhunter.manager.BountyManagerImpl;
import it.bitrule.moonrise.component.Identity;
import it.bitrule.moonrise.registry.IdentityRegistry;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

@RequiredArgsConstructor
public final class PlayerDeathListener implements org.bukkit.event.Listener {

    private final @NonNull IdentityRegistry identityRegistry;
    private final @NonNull BountyManagerImpl bountyManager;
    private final @NonNull List<String> onCompleteCommands;
    private final @NonNull JavaPlugin owner;

    @EventHandler
    public void onPlayerDeathEvent(final @NonNull PlayerDeathEvent ev) {
        final Player victim = ev.getEntity();
        if (!victim.isConnected()) return;

        final Player killer = ev.getEntity().getKiller();
        if (killer == null || !killer.isConnected()) return;

        final Identity victimIdentity = this.identityRegistry.findById(victim.getUniqueId());
        if (victimIdentity == null) {
            throw new IllegalStateException("Handling PlayerDeathEvent but we could not find the identity of the victim");
        }

        final Identity killerIdentity = this.identityRegistry.findById(killer.getUniqueId());
        if (killerIdentity == null) {
            throw new IllegalStateException("Handling PlayerDeathEvent but we could not find the identity of the killer");
        }

        // Completes the bounty associated with the victim
        this.bountyManager.complete(victimIdentity, killerIdentity)
                .whenComplete((completed, ex) -> {
                    if (ex != null) {
                        killer.sendMessage(
                                Component.text("An error occurred while marking the bounty of ")
                                        .append(Component.text(victim.getName()))
                                        .append(Component.text(" as completed"))
                                        .append(Component.newline())
                                        .append(Component.text("Details: "))
                                        .append(Component.text(ex.getMessage()))
                                        .color(NamedTextColor.RED)
                        );
                    } else if (completed) {
                        killer.sendMessage(
                                Component.text("Bounty of ")
                                        .append(Component.text(victim.getName()))
                                        .append(Component.text(" has been completed"))
                                        .color(NamedTextColor.GREEN)
                        );

                        Bukkit.getGlobalRegionScheduler().run(
                                this.owner,
                                ignored -> {
                                    for (final String command : this.onCompleteCommands) {
                                        Bukkit.dispatchCommand(
                                                Bukkit.getConsoleSender(),
                                                command.replace("<player>", killer.getName())
                                        );
                                    }
                                }
                        );

                        // TODO: Notify the killer about he has been rewarded for killing a victim
                        // with a bounty
                        // TODO: Notify the victim about someone has claimed their bounty
                        // TODO: Notify the contributors of the bounty about the bounty has been claimed. THIS MUST BE DONE IN THE GRPC SERVER!!!!
                        // TODO: Notify across all sub-servers about the bounty has been claimed. THIS MUST BE DONE IN THE GRPC SERVER
                    }
                });
    }
}
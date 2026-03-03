package it.bitrule.bountyhunter.manager;

import com.google.inject.Key;
import it.bitrule.bountyhunter.i18n;
import it.bitrule.bountyhunter.proto.BountyContributeAck;
import it.bitrule.bountyhunter.shared.components.BountyEntry;
import it.bitrule.bountyhunter.repository.Repository;
import it.bitrule.bountyhunter.shared.manager.BountyManager;
import it.bitrule.bountyhunter.shared.registry.BountiesRegistry;
import it.bitrule.essentials.Main;
import it.bitrule.essentials.registry.CurrenciesRegistry;
import it.bitrule.moonrise.component.Identity;
import lombok.NonNull;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.Configuration;
import org.bukkit.entity.Player;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class BountyManagerImpl extends BountyManager {

    private final @NonNull Set<UUID> outstandingContributionRequests = new HashSet<>();
    private final @NonNull Set<UUID> outstandingCompletionRequests = new HashSet<>();

    private final @NonNull Repository repository;
    private final @NonNull Logger logger;

    /**
     * If true, the plugin will do a broadcast when someone completes a bounty.
     * This broadcast will be sent across all sub-servers associated to this
     * server type.
     */
    private boolean announceCompletedBounty = false;
    /**
     * If true, the plugin will do a broadcast when someone contributes to a bounty.
     * This broadcast will be sent across all sub-servers associated to this
     * server type.
     */
    private boolean announceNewContribution = false;
    /**
     * If true, the plugin will do a broadcast when someone completes a bounty.
     * This broadcast will be sent across all sub-servers associated to this
     * server type.
     */
    private boolean announceNewBounty = false;

    public BountyManagerImpl(
            @NonNull BountiesRegistry registry,
            @NonNull Repository repository,
            @NonNull Logger logger
    ) {
        super(registry);

        this.repository = repository;
        this.logger = logger;
    }

    public void load(
            final @NonNull Configuration configuration,
            final @NonNull String serverId
    ) {
        this.announceCompletedBounty = configuration.getBoolean("announce_completed_bounty", false);
        this.announceNewContribution = configuration.getBoolean("announce_new_contribution", false);
        this.announceNewBounty = configuration.getBoolean("announce_new_bounty", false);

        final String currencyName = configuration.getString("bounty_currency_name");
        if (currencyName == null) {
            throw new IllegalStateException("Could not find the 'bounty_currency_name' in the config");
        }

        final CurrenciesRegistry currenciesRegistry = Main.getInjectableInstance(Key.get(CurrenciesRegistry.class));
        if (currenciesRegistry == null) {
            throw new IllegalStateException("Could not find the CurrenciesRegistry");
        }

        this.repository.retrieveAll(
                (received, success, batchIndex) ->
                this.logger.info(
                        "[Client - {}] Discovered {} bounties out of {} (Batch index: {})",
                        serverId,
                        success,
                        received,
                        batchIndex
                ),
                this.registry::put,
                total -> this.logger.info(
                        "[Client - {}] Established connection with the grpc server. Expecting to receive {} bounties",
                        serverId,
                        total
                ),
                ex -> this.logger.error(
                        "[Client - {}] An error occurred while trying to retrieve the bounties",
                        serverId,
                        ex
                ),
                configuration.getInt("retrieve_batch_size", 100)
        );
    }

    public @NonNull CompletableFuture<BountyContributeAck> contribute(
            final @NonNull Identity recipient,
            final @NonNull Player sender,
            final int amount
    ) {
        if (!this.outstandingContributionRequests.add(sender.getUniqueId()))
            return CompletableFuture.failedFuture(new IllegalStateException("You already have an outstanding request"));

        final String recipientName = recipient.getCurrentName();
        if (recipientName == null)
            return CompletableFuture.failedFuture(new IllegalStateException("Could not find the name of the recipient"));

        final CompletableFuture<BountyContributeAck> future = this.repository.contribute(
                recipientName,
                recipient.getId(),

                sender.getName(),
                sender.getUniqueId(),

                amount
        );
        future.whenComplete((ack, ex) -> {
            this.outstandingContributionRequests.remove(sender.getUniqueId());

            if (ex != null) return;

            this.onContribute(
                    recipientName,
                    recipient.getId(),

                    sender.getName(),
                    sender.getUniqueId(),

                    ack.getSenderTotalReward(),
                    ack.getTotalRewards(),
                    amount
            );
        });

        return future;
    }

    /**
     * This will apply the contribution to the bounty entry associated with the recipient
     * this method is called when the grpc server replies to the apply request or when
     * the nats message is received by the sub-servers. This method is something internal and
     * should not be called by the user
     * @param recipientName the name of the recipient
     * @param recipientId the id of the recipient
     * @param senderName the name of the sender
     * @param senderId the id of the sender
     * @param ackSenderTotalReward the amount of the ack
     * @param ackTotalReward the amount of the ack
     * @param amount the amount of the contribution
     */
    public int onContribute(
            final @NonNull String recipientName,
            final @NonNull UUID recipientId,

            final @NonNull String senderName,
            final @NonNull UUID senderId,

            final int ackSenderTotalReward,
            final int ackTotalReward,
            final int amount
    ) {
        final int oldTotalReward = super.onContribute(
                recipientName,
                recipientId,

                senderName,
                senderId,

                ackSenderTotalReward,
                ackTotalReward,
                amount
        );
        if (oldTotalReward == 0 && this.announceNewBounty) {
            // TODO: Broadcast a message to let know about the new bounty
            Bukkit.broadcast(
                    Component.text(
                            senderName + " created a new bounty of " + amount + "$ for " + recipientName,
                            NamedTextColor.GREEN
                    )
            );
        } else if (oldTotalReward > 0 && this.announceNewContribution) {
            Bukkit.broadcast(i18n.BROADCAST_NEW_CONTRIBUTION.build(
                    senderName,
                    recipientName,
                    amount,
                    ackTotalReward
            ));
        }

        return oldTotalReward;
    }

    /**
     * Completes the bounty associated with the victim. This will
     * send a grpc request to our service to let know about the
     * completion of the bounty. Then the grpc server will emit
     * a nats message to all sub-servers to let them know about
     * the bounty completion.
     * <br>
     * If the victim is already on outstanding completion requests,
     * this method will ignore the request to prevent multiple
     * completion requests for the same victim
     * <br>
     * When the grpc server replies to the request, the victim
     * will be removed from the bounties registry and the killer
     * will receive the bounty reward.
     *
     * @param victim the bukkit player who was killed
     * @param killer the bukkit player who killed the victim
     */
    public @NonNull CompletableFuture<Boolean> complete(final @NonNull Identity victim, final @NonNull Identity killer) {
        final UUID victimId = victim.getId();

        final BountyEntry entry = this.registry.findById(victimId);
        if (entry == null) return CompletableFuture.completedFuture(false);

        // If the victim is already on outstanding completion requests, we ignore the request
        // to prevent multiple completion requests for the same victim
        if (!this.outstandingCompletionRequests.add(victimId))
            return CompletableFuture.failedFuture(new IllegalArgumentException("Victim is already on outstanding completion requests"));

        final String killerName = killer.getCurrentName();
        if (killerName == null)
            return CompletableFuture.failedFuture(new IllegalStateException("Could not find the name of the killer"));

        final String victimName = victim.getCurrentName();
        if (victimName == null)
            return CompletableFuture.failedFuture(new IllegalStateException("Could not find the name of the victim"));

        final CompletableFuture<Boolean> future = new CompletableFuture<>();
        this.repository.complete(victimId, killer.getId())
                .whenComplete((ackReward, ex) -> {
                    this.outstandingCompletionRequests.remove(victimId);

                    if (ex != null) {
                        this.logger.error(
                                "[Bounty - {}] An error occurred while '{}' trying to redeem the rewards.",
                                victimName,
                                killerName,
                                ex
                        );
                        future.completeExceptionally(ex);
                        return;
                    }

                    try {
                        this.onComplete(victim, killerName, ackReward);
                        future.complete(true);
                    } catch (final Exception ex2) {
                        this.logger.error(
                                "[Bounty - {}] An error occurred while trying to post-redeem the bounty of '{}'",
                                victimName,
                                killerName,
                                ex2
                        );
                        future.completeExceptionally(ex2);
                    }
                });

        return future;
    }

    public void onComplete(
            final @NonNull Identity recipient,
            final @NonNull String killerName,
            final int ackReward
    ) {
        super.onComplete(recipient, killerName, ackReward);

        if (!this.announceCompletedBounty) return;

        Bukkit.broadcast(
                Component.text("[Bounty Hunter] ")
                        .append(Component.text(killerName))
                        .append(Component.text(" redeemed the bounty of "))
                        .append(Component.text(Objects.requireNonNullElse(recipient.getCurrentName(), "Unknown")))
                        .append(Component.text(" for "))
                        .append(Component.text(ackReward))
                        .append(Component.text(" $"))
                        .color(NamedTextColor.GREEN)
        );
    }
}
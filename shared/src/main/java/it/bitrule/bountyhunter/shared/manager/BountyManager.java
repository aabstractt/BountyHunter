package it.bitrule.bountyhunter.shared.manager;

import it.bitrule.bountyhunter.shared.components.BountyEntry;
import it.bitrule.bountyhunter.shared.components.Contribution;
import it.bitrule.bountyhunter.shared.registry.BountiesRegistry;
import it.bitrule.moonrise.component.Identity;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;

import java.util.Objects;
import java.util.UUID;

@RequiredArgsConstructor
public abstract class BountyManager {

    protected final @NonNull BountiesRegistry registry;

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
     * @return the total reward before the contribution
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
        final BountyEntry entry = Objects.requireNonNullElse(
                this.registry.findById(recipientId),
                new BountyEntry(recipientName)
        );

        int oldTotalReward = entry.getTotalReward();
        // If the bounty has no rewards, we add it to the registry
        if (oldTotalReward == 0) this.registry.put(recipientId, entry);

        final Contribution contribution = entry.getContributions().computeIfAbsent(senderId, ignored -> new Contribution(senderId, senderName));

        final int newAmount = contribution.getAmount() + amount;
        if (newAmount != ackSenderTotalReward) {
            throw new IllegalStateException("The amount of the local contribution is not the same as the amount of the ack");
        }

        final int newTotalReward = entry.getTotalReward() + amount;
        if (newTotalReward != ackTotalReward) {
            throw new IllegalStateException("The total reward of the local contribution is not the same as the total reward of the ack");
        }

        contribution.setTimestamp(System.currentTimeMillis());
        contribution.setAmount(newAmount);

        entry.setTotalReward(newTotalReward);

        return oldTotalReward;
    }

    public void onComplete(
            final @NonNull Identity recipient,
            final @NonNull String killerName,
            final int ackReward
    ) {
        final String recipientName = recipient.getCurrentName();
        if (recipientName == null) {
            throw new IllegalStateException("Could not find the name of the recipient");
        }

        final BountyEntry entry = this.registry.remove(recipient.getId());
        if (entry == null) {
            throw new IllegalStateException("Could not find the bounty entry");
        }

        if (ackReward <= 0) {
            throw new IllegalStateException("StreamObserver: Could not find the ack reward");
        }

        if (entry.getTotalReward() != ackReward) {
            throw new IllegalStateException("The total reward is not the same as the ack");
        }

        entry.getContributions().clear();

        // TODO: Give the economy reward to the killer
    }
}
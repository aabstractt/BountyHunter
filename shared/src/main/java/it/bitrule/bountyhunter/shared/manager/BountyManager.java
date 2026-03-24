package it.bitrule.bountyhunter.shared.manager;

import it.bitrule.bountyhunter.shared.components.BountyEntry;
import it.bitrule.bountyhunter.shared.components.Contribution;
import it.bitrule.bountyhunter.shared.components.ContributionResult;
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
     * @param amount the amount of the contribution
     * @return the total reward before the contribution
     */
    public @NonNull ContributionResult onContribute(
            final @NonNull String recipientName,
            final @NonNull UUID recipientId,

            final @NonNull String senderName,
            final @NonNull UUID senderId,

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

        contribution.setTimestamp(System.currentTimeMillis());

        final int newAmount = contribution.getAmount() + amount;
        contribution.setAmount(newAmount);

        final int newTotalReward = entry.getTotalReward() + amount;
        entry.setTotalReward(newTotalReward);

        entry.setDirty(true);

        return new ContributionResult(
                newAmount,
                oldTotalReward,
                newTotalReward
        );
    }

    public int onComplete(
            final @NonNull Identity recipient,
            final @NonNull String senderName
    ) {
        final String recipientName = recipient.getCurrentName();
        if (recipientName == null) {
            throw new IllegalStateException("Could not find the name of the recipient");
        }

        final BountyEntry entry = this.registry.remove(recipient.getId());
        if (entry == null) {
            throw new IllegalStateException("Could not find the bounty entry");
        }

        entry.getContributions().clear();

        return entry.getTotalReward();
    }
}
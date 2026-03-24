package it.bitrule.bountyhunter.shared.components;

import lombok.Data;
import lombok.NonNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Data
public final class BountyEntry {

    public final static @NonNull String COMPLETE_NOTIFICATION_TOPIC = "bountyhunter.complete";
    public final static @NonNull String CONTRIBUTE_NOTIFICATION_TOPIC = "bountyhunter.contribute";

    /**
     * The entries of contributions to this bounty.
     */
    private final @NonNull Map<UUID, Contribution> contributions = new ConcurrentHashMap<>();
    /**
     * The known name of the player associated with this
     * bounty entry. This name can be updated when the
     * associated {@link it.bitrule.moonrise.component.Identity} logs in
     * at the network.
     */
    private @NonNull String name;
    /**
     * The total amount of this bounty. This is the amount
     * that the player will receive when they kill the
     * player associated with this bounty entry. Each contribution
     * increases the total amount of the bounty.
     */
    private int totalReward;
    /**
     * Whether the bounty is dirty or not.
     * A dirty bounty is a bounty that has changes
     * that have not been saved to the database.
     * So when the grpc server shuts down, we need to
     * save the dirty bounties to the database.
     */
    private boolean dirty = false;
}
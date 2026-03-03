package it.bitrule.bountyhunter.shared.components;

import lombok.Data;
import lombok.NonNull;

import java.util.UUID;

@Data
public final class Contribution {

    /**
     * The mojang id of the player who contributed.
     */
    private final @NonNull UUID id;
    /**
     * The name of the player who contributed.
     * This name can be updated when the associated {@link it.bitrule.moonrise.component.Identity} logs in
     * at the network.
     */
    private @NonNull String name;
    /**
     * The timestamp of the last time the player contributed to the bounty.
     */
    private long timestamp;
    /**
     * The amount of the bounty that was contributed by the player.
     */
    private int amount;
}
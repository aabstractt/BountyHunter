package it.bitrule.bountyhunter.shared.registry;

import it.bitrule.bountyhunter.shared.components.BountyEntry;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public final class BountiesRegistry {

    private final @NonNull Map<UUID, BountyEntry> entries = new ConcurrentHashMap<>();

    /**
     * Finds the entry associated with the id.
     * @param id the id of the entry
     * @return the entry associated with the id
     */
    public @Nullable BountyEntry findById(final @NonNull UUID id) {
        return this.entries.get(id);
    }

    /**
     * Adds the entry to the registry. This must be called when the bounty is created
     * or when the grpc client loads the bounties from the database.
     * @param id the mojang id of the player associated with the bounty
     * @param entry the entry to add
     */
    public void put(final @NonNull UUID id, final @NonNull BountyEntry entry) {
        this.entries.put(id, entry);
    }

    /**
     * Removes the entry associated with the id. This only must be called
     * when the bounty is redeemed, so we can remove the entry from the registry and
     * the grpc server must delete the entry from the database.
     * @param id the id of the entry
     * @return the entry that was removed
     */
    public @Nullable BountyEntry remove(final @NonNull UUID id) {
        return this.entries.remove(id);
    }

    /**
     * Returns a collection of entries ordered by the bounty amount.
     * The entries are ordered from the highest to the lowest bounty
     * @return a collection of entries ordered by the bounty amount
     */
    public @NonNull Collection<Map.Entry<UUID, BountyEntry>> entriesOrdered() {
        // Order the entries from the highest to the lowest bounty
        return this.entries.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(
                        Comparator.comparingInt(BountyEntry::getTotalReward).reversed()
                ))
                .toList();
    }

    public @NonNull Set<Map.Entry<UUID, BountyEntry>> dirtyEntries() {
        return this.entries.entrySet().stream()
                .filter(entry -> entry.getValue().isDirty())
                .collect(Collectors.toSet());
    }
}
package it.bitrule.bountyhunter.repository;

import it.bitrule.bountyhunter.proto.BountyContributeAck;
import it.bitrule.bountyhunter.shared.components.BountyEntry;
import lombok.NonNull;
import org.apache.logging.log4j.util.TriConsumer;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public interface Repository {

    /**
     * Retrieves all bounties stored on our backend.
     * @param postDiscover the callback to call when the discovery of all entries is done. The first argument
     *                     is the number of entries received, the second argument is the total number of entries successfully received
     *                     and the third argument is the batch index
     * @param onDiscover the callback to call when a bounty is discovered (the id and the bounty entry)
     * @param onEstablish the callback to call when a connection is established. This is called once
     *                    the connection is established and the first batch of entries is received,
     *                    also we handle the amount of entries expected to be received in total
     * @param onError the callback to call when an error occurs
     * @param batchSize the batch size to retrieve per response
     */
    void retrieveAll(
            final @NonNull TriConsumer<Integer, Integer, Integer> postDiscover,
            final @NonNull BiConsumer<UUID, BountyEntry> onDiscover,
            final @NonNull Consumer<Integer> onEstablish,
            final @NonNull Consumer<Throwable> onError,
            final int batchSize
    );

    /**
     * Sends a contribution request to our grpc server.
     * @param recipientName the name of the recipient
     * @param recipientId the id of the recipient (UUID)
     * @param senderName the name of the sender
     * @param senderId the id of the sender (UUID)
     * @param amount the amount to contribute
     * @return the ack of the grpc server
     */
    @NonNull CompletableFuture<BountyContributeAck> contribute(
            final @NonNull String recipientName,
            final @NonNull UUID recipientId,

            final @NonNull String senderName,
            final @NonNull UUID senderId,

            final int amount
    );

    /**
     * Completes the bounty of the recipient
     * @param recipientId the id of the recipient who has the bounty
     * @param winnerId the id of the player who won the bounty
     * @return a future that completes when the bounty is completed
     */
    @NonNull CompletableFuture<Integer> complete(
            final @NonNull UUID recipientId,
            final @NonNull UUID winnerId
    );
}
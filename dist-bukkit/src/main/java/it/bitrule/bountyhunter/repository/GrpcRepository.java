package it.bitrule.bountyhunter.repository;

import com.google.inject.Key;
import com.google.inject.TypeLiteral;
import io.grpc.ManagedChannel;
import io.grpc.stub.StreamObserver;
import it.bitrule.bountyhunter.proto.*;
import it.bitrule.bountyhunter.shared.components.BountyEntry;
import it.bitrule.bountyhunter.shared.components.Contribution;
import it.bitrule.moonrise.BoostrapPlugin;
import it.bitrule.serverpulse.manager.ServerManager;
import lombok.NonNull;
import org.apache.logging.log4j.util.TriConsumer;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class GrpcRepository implements Repository {

    private final @NonNull BountyServiceGrpc.BountyServiceBlockingStub blockingStub;
    private final @NonNull BountyServiceGrpc.BountyServiceStub asyncStub;
    private final @NonNull JavaPlugin owner;

    public GrpcRepository(
            final @NonNull ManagedChannel managedChannel,
            final @NonNull JavaPlugin owner
    ) {
        this.blockingStub = BountyServiceGrpc.newBlockingStub(managedChannel);
        this.asyncStub = BountyServiceGrpc.newStub(managedChannel);
        this.owner = owner;
    }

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
    @Override
    public void retrieveAll(
            final @NonNull TriConsumer<Integer, Integer, Integer> postDiscover,
            final @NonNull BiConsumer<UUID, BountyEntry> onDiscover,
            final @NonNull Consumer<Integer> onEstablish,
            final @NonNull Consumer<Throwable> onError,
            final int batchSize
    ) {
        final AtomicBoolean establishedAtomic = new AtomicBoolean(false);
        final AtomicInteger batchIndex = new AtomicInteger(0);

        this.asyncStub.retrieve(
                ServiceHandshakeRequest.newBuilder()
                        .setBatchSize(batchSize)
                        .build(),
                new StreamObserver<>() {
                    @Override
                    public void onNext(ServiceHandshakeAck ack) {
                        for (final BountySchema bountySchema : ack.getEntriesList()) {
                            final BountyEntry entry = new BountyEntry(bountySchema.getName());
                            entry.setTotalReward(bountySchema.getTotalReward());

                            for (final BountySchema.ContributionSchema contributionSchema : bountySchema.getContributionsList()) {
                                final String id = contributionSchema.getId();
                                if (id.isBlank()) {
                                    throw new IllegalStateException("Could not find the id of the contribution");
                                }

                                final String contributorName = contributionSchema.getName();
                                if (contributorName.isBlank()) {
                                    throw new IllegalStateException("Could not find the name of the contributor");
                                }

                                final Contribution contribution = new Contribution(UUID.fromString(id), contributorName);
                                contribution.setTimestamp(contributionSchema.getTimestamp());
                                contribution.setAmount(contributionSchema.getAmount());

                                entry.getContributions().put(contribution.getId(), contribution);
                            }

                            onDiscover.accept(UUID.fromString(bountySchema.getId()), entry);
                        }

                        postDiscover.accept(
                                ack.getEntriesCount(),
                                ack.getTotal(),
                                batchIndex.incrementAndGet()
                        );

                        if (!establishedAtomic.compareAndSet(false, true)) return;

                        onEstablish.accept(ack.getTotal());
                    }

                    @Override
                    public void onError(Throwable t) {
                        onError.accept(t);
                    }

                    @Override
                    public void onCompleted() {}
                }
        );
    }

    /**
     * Sends a contribution request to our grpc server.
     *
     * @param recipientName the name of the recipient
     * @param recipientId   the id of the recipient (UUID)
     * @param senderName    the name of the sender
     * @param senderId      the id of the sender (UUID)
     * @param amount        the amount to contribute
     * @return the ack of the grpc server
     */
    @Override
    public @NonNull CompletableFuture<BountyContributeAck> contribute(
            final @NonNull String recipientName,
            final @NonNull UUID recipientId,

            final @NonNull String senderName,
            final @NonNull UUID senderId,

            final int amount
    ) {
        final CompletableFuture<BountyContributeAck> future = new CompletableFuture<>();
        Bukkit.getAsyncScheduler().runNow(
                this.owner,
                ignored -> {
                    try {
                        future.complete(
                                this.blockingStub.contribute(
                                        BountyContributeRequest.newBuilder()
                                                .setSenderId(senderId.toString())
                                                .setSenderName(senderName)
                                                .setRecipientId(recipientId.toString())
                                                .setRecipientName(recipientName)
                                                .setAmount(amount)
                                                .setOrigin(ServerManager.getInstance().currentId())
                                                .build()
                                )
                        );
                    } catch (final Exception ex) {
                        future.completeExceptionally(ex);
                    }
                }
        );
        return future;
    }

    /**
     * Completes the bounty of the recipient
     *
     * @param recipientId the id of the recipient who has the bounty
     * @param winnerId    the id of the player who won the bounty
     * @return a future that completes when the bounty is completed
     */
    @Override
    public @NonNull CompletableFuture<Integer> complete(
            final @NonNull UUID recipientId,
            final @NonNull UUID winnerId
    ) {
        final CompletableFuture<Integer> future = new CompletableFuture<>();

        Bukkit.getAsyncScheduler().runNow(
                this.owner,
                ignored -> {
                    try {
                        final CompleteBountyAck ack = this.blockingStub.complete(
                                CompleteBountyRequest.newBuilder()
                                        .setRecipientId(recipientId.toString())
                                        .setSenderId(winnerId.toString())
                                        .build()
                        );
                        if (!ack.isInitialized()) {
                            throw new IllegalStateException("StreamObserver: Could not find the ack");
                        }

                        future.complete(
                                ack.getReward()
                        );
                    } catch (final Exception ex) {
                        future.completeExceptionally(ex);
                    }
                }
        );
        return future;
    }

    public static @NonNull GrpcRepository create(final @NonNull JavaPlugin owner) {
        final ManagedChannel managedChannel = BoostrapPlugin.getInjectableInstance(Key.get(new TypeLiteral<>() {}));
        if (managedChannel == null) {
            throw new IllegalStateException("Could not find the ManagedChannel");
        }

        return new GrpcRepository(managedChannel, owner);
    }
}
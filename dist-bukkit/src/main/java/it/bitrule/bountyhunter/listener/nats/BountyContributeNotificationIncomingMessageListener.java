package it.bitrule.bountyhunter.listener.nats;

import com.google.protobuf.Message;
import it.bitrule.bountyhunter.proto.BountyContributeNotification;
import it.bitrule.bountyhunter.shared.components.BountyEntry;
import it.bitrule.bountyhunter.shared.manager.BountyManager;
import it.bitrule.moonrise.component.Identity;
import it.bitrule.moonrise.registry.IdentityRegistry;
import it.bitrule.serverpulse.manager.ServerManager;
import it.bitrule.serverpulse.nats.IncomingMessageListener;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class BountyContributeNotificationIncomingMessageListener extends IncomingMessageListener<BountyContributeNotification> {

    private final @NonNull IdentityRegistry identityRegistry;
    private final @NonNull BountyManager bountyManager;

    public BountyContributeNotificationIncomingMessageListener(
            final @NonNull IdentityRegistry identityRegistry,
            final @NonNull BountyManager bountyManager
    ) {
        super(BountyContributeNotification.parser(), BountyEntry.CONTRIBUTE_NOTIFICATION_TOPIC);

        this.identityRegistry = identityRegistry;
        this.bountyManager = bountyManager;
    }

    /**
     * Called when a message is received
     *
     * @param origin the origin of the message
     * @param msg    the message
     * @return the message to send back to the origin. This only applies if the origin expects a response
     */
    @Override
    public @Nullable Message onMessage(@NonNull String origin, @NonNull BountyContributeNotification msg) {
        final String downstreamId = msg.getOrigin();
        if (downstreamId.isBlank()) {
            throw new IllegalStateException("Could not find the downstream id");
        }

        // Ignore the message if the downstream is the current server
        if (ServerManager.getInstance().currentId().equals(downstreamId)) return null;

        final Identity senderIdentity = this.identityRegistry.findById(UUID.fromString(msg.getSenderId()));
        if (senderIdentity == null) {
            throw new IllegalStateException("Could not find the sender identity");
        }

        final String senderName = senderIdentity.getCurrentName();
        if (senderName == null) {
            throw new IllegalStateException("Could not find the sender name");
        }

        final String recipientName = msg.getRecipientName();
        if (recipientName.isBlank()) {
            throw new IllegalStateException("Could not find the recipient name");
        }

        this.bountyManager.onContribute(
                recipientName,
                UUID.fromString(msg.getRecipientId()),

                senderName,
                senderIdentity.getId(),

                msg.getAmount()
        );
        return null;
    }
}
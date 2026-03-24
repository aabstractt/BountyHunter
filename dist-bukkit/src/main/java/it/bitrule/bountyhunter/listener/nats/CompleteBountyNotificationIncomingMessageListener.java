package it.bitrule.bountyhunter.listener.nats;

import com.google.protobuf.Message;
import it.bitrule.bountyhunter.proto.CompleteBountyNotification;
import it.bitrule.bountyhunter.shared.components.BountyEntry;
import it.bitrule.bountyhunter.shared.manager.BountyManager;
import it.bitrule.moonrise.component.Identity;
import it.bitrule.moonrise.registry.IdentityRegistry;
import it.bitrule.serverpulse.nats.IncomingMessageListener;
import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class CompleteBountyNotificationIncomingMessageListener extends IncomingMessageListener<CompleteBountyNotification> {

    private final @NonNull IdentityRegistry identityRegistry;
    private final @NonNull BountyManager bountyManager;

    public CompleteBountyNotificationIncomingMessageListener(
            final @NonNull IdentityRegistry identityRegistry,
            final @NonNull BountyManager bountyManager
    ) {
        super(CompleteBountyNotification.parser(), BountyEntry.COMPLETE_NOTIFICATION_TOPIC);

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
    public @Nullable Message onMessage(@NonNull String origin, @NonNull CompleteBountyNotification msg) {
        final String senderName = msg.getSenderName();
        if (senderName.isBlank()) {
            throw new IllegalStateException("Could not find the sender name");
        }

        final String recipientId = msg.getRecipientId();
        if (recipientId.isBlank()) {
            throw new IllegalStateException("Could not find the recipient id");
        }

        final Identity recipientIdentity = this.identityRegistry.findById(UUID.fromString(recipientId));
        if (recipientIdentity == null) {
            throw new IllegalStateException("Could not find the recipient identity");
        }

        this.bountyManager.onComplete(
                recipientIdentity,
                senderName
        );

        return null;
    }
}
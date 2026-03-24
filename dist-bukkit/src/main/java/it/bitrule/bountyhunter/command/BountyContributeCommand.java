package it.bitrule.bountyhunter.command;

import it.bitrule.bountyhunter.i18n;
import it.bitrule.bountyhunter.manager.BountyManagerImpl;
import it.bitrule.essentials.component.Currency;
import it.bitrule.essentials.manager.CurrenciesManager;
import it.bitrule.moonrise.component.Identity;
import it.bitrule.moonrise.proto.DebugStage;
import it.bitrule.moonrise.usecase.SearchIdentityByNameUseCase;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import revxrsal.commands.annotation.CommandPlaceholder;
import revxrsal.commands.annotation.Range;
import revxrsal.commands.orphan.OrphanCommand;

import java.util.Optional;

@RequiredArgsConstructor
public final class BountyContributeCommand implements OrphanCommand {

    private final @NonNull SearchIdentityByNameUseCase searchIdentityByNameUseCase;
    private final @NonNull BountyManagerImpl bountyManager;

    private final @NonNull String currencyName;
    private final @NonNull Logger logger;

    @CommandPlaceholder
    public void execute(
            final @NonNull Player sender,
            final @Nullable Identity recipient,
            final @Range(min = 1) int amount
    ) {
        if (recipient == null) {
            sender.sendMessage(Component.text("Could not find the recipient", NamedTextColor.RED));
        } else {
            this.dispatch(sender, recipient, amount);
        }
    }

    @CommandPlaceholder
    public void execute(
            final @NonNull Player sender,
            final @Nullable String recipient,
            final @Range(min = 1) int amount
    ) {
        if (recipient == null || recipient.isBlank()) {
            sender.sendMessage(Component.text("You should specify a recipient", NamedTextColor.RED));
        } else {
            this.searchIdentityByNameUseCase.execute(
                    DebugStage.DEVELOPMENT,
                    recipient
            ).thenAccept(recipient0 -> {
                if (recipient0 == null) {
                    sender.sendMessage(Component.text("Could not find the recipient", NamedTextColor.RED));
                } else {
                    this.dispatch(sender, recipient0, amount);
                }
            }).exceptionally(ex -> {
                this.logger.error(
                        "[Bounty - {}] An error occurred while searching for the recipient",
                        sender.getName(),
                        ex.getCause()
                );

                sender.sendMessage(Component.text("An error occurred while searching for the recipient", NamedTextColor.RED));
                return null;
            });
        }
    }

    private void dispatch(
            final @NonNull Player sender,
            final @NonNull Identity recipient,
            final int amount
    ) {
        final String recipientName;

        final Currency currency = Optional.ofNullable(CurrenciesManager.getInstance().findById(sender.getUniqueId()))
                .flatMap(currencies -> currencies.stream()
                        .filter(c -> c.getName().equals(this.currencyName))
                        .findFirst()
                )
                .orElse(null);
        if (currency == null || amount > currency.getAmount()) {
            sender.sendMessage(i18n.NO_ENOUGH_BALANCE.build(amount));
        } else if ((recipientName = recipient.getCurrentName()) == null) {
            sender.sendMessage(Component.text("Unable to find the recipient", NamedTextColor.RED));
        } else {
            this.bountyManager.contribute(recipient, sender, amount)
                    .thenAccept(ack -> {
                        currency.setAmount(currency.getAmount() - amount);
                        sender.sendMessage(i18n.SUCCESSFULLY_CONTRIBUTED.build(
                                recipientName,
                                amount,
                                ack.getTotalRewards()
                        ));
                    })
                    .exceptionally(ex -> {
                        final Throwable cause = ex.getCause();
                        this.logger.error(
                                "[Bounty - {}] An error occurred while trying to contribute to the bounty of '{}'",
                                sender.getName(),
                                recipientName,
                                ex
                        );
                        sender.sendMessage(
                                Component.text("An error occurred while trying to contribute to the bounty of ")
                                        .append(Component.text(recipientName, NamedTextColor.YELLOW))
                                        .append(Component.newline())
                                        .append(Component.text("Details: ", NamedTextColor.RED))
                                        .append(Component.text(cause.getMessage(), NamedTextColor.RED))
                        );
                        return null;
                    });
        }
    }
}
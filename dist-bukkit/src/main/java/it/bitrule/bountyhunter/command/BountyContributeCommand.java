package it.bitrule.bountyhunter.command;

import it.bitrule.bountyhunter.i18n;
import it.bitrule.bountyhunter.manager.BountyManagerImpl;
import it.bitrule.essentials.component.Currency;
import it.bitrule.essentials.registry.CurrenciesRegistry;
import it.bitrule.moonrise.component.Identity;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.slf4j.Logger;
import revxrsal.commands.annotation.Range;
import revxrsal.commands.annotation.Subcommand;
import revxrsal.commands.orphan.OrphanCommand;

import java.util.Optional;

@RequiredArgsConstructor
public final class BountyContributeCommand implements OrphanCommand {

    private final @NonNull CurrenciesRegistry currenciesRegistry;
    private final @NonNull BountyManagerImpl bountyManager;

    private final @NonNull String currencyName;
    private final @NonNull Logger logger;

    @Subcommand("<recipient> <amount>")
    public void execute(
            final @NonNull Player sender,
            final @NonNull Identity recipient,
            final @Range(min = 1) int amount
    ) {
        final String recipientName;

        final Currency currency = Optional.ofNullable(this.currenciesRegistry.findById(sender.getUniqueId()))
                .flatMap(currencies -> currencies.stream().filter(c -> c.getName().equals(this.currencyName)).findFirst())
                .orElse(null);
        if (currency == null) {
            sender.sendMessage(Component.text("Could not find the currency named '" + this.currencyName + "'", NamedTextColor.RED));
        } else if (amount > currency.getAmount()) {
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
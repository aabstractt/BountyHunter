package it.bitrule.bountyhunter;

import com.google.inject.Key;
import com.google.inject.TypeLiteral;
import it.bitrule.bountyhunter.command.BountiesCommand;
import it.bitrule.bountyhunter.command.BountyContributeCommand;
import it.bitrule.bountyhunter.listener.IdentityLogInListener;
import it.bitrule.bountyhunter.listener.PlayerDeathListener;
import it.bitrule.bountyhunter.listener.nats.BountyContributeNotificationIncomingMessageListener;
import it.bitrule.bountyhunter.listener.nats.CompleteBountyNotificationIncomingMessageListener;
import it.bitrule.bountyhunter.manager.BountyManagerImpl;
import it.bitrule.bountyhunter.proto.BountyContributeNotification;
import it.bitrule.bountyhunter.proto.CompleteBountyNotification;
import it.bitrule.bountyhunter.repository.GrpcRepository;
import it.bitrule.bountyhunter.shared.components.BountyEntry;
import it.bitrule.bountyhunter.shared.registry.BountiesRegistry;
import it.bitrule.essentials.registry.CurrenciesRegistry;
import it.bitrule.moonrise.BoostrapPlugin;
import it.bitrule.moonrise.dispatcher.NatsDispatcher;
import it.bitrule.moonrise.registry.IdentityRegistry;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import revxrsal.commands.orphan.Orphans;

public final class Main extends JavaPlugin {

    @Override
    public void onEnable() {
        this.saveDefaultConfig();
        i18n.adjust(this, "i18n.properties");

        final IdentityRegistry identityRegistry = BoostrapPlugin.getInjectableInstance(Key.get(new TypeLiteral<>() {}));
        if (identityRegistry == null) {
            throw new IllegalStateException("Could not retrieve the IdentityRegistry from the injector");
        }

        final NatsDispatcher natsDispatcher = BoostrapPlugin.getInjectableInstance(Key.get(new TypeLiteral<>() {}));
        if (natsDispatcher == null) {
            throw new IllegalStateException("Could not retrieve the NatsDispatcher from the injector");
        }

        final CurrenciesRegistry currenciesRegistry = it.bitrule.essentials.Main.getInjectableInstance(Key.get(new TypeLiteral<>() {}));
        if (currenciesRegistry == null) {
            throw new IllegalStateException("Could not retrieve the CurrenciesRegistry from the injector");
        }

        final String currencyName = this.getConfig().getString("bounty_currency_name");
        if (currencyName == null) {
            throw new IllegalStateException("Could not find the 'bounty_currency_name' in the config");
        }

        final BountiesRegistry registry = new BountiesRegistry();
        final BountyManagerImpl bountyManager = new BountyManagerImpl(
                registry,
                GrpcRepository.create(this),
                this.getComponentLogger()
        );
        bountyManager.load(
                this.getConfig(),
                BoostrapPlugin.getServerId()
        );

        BoostrapPlugin.registerCommand(Orphans.path("bounty")
                .handler(new BountiesCommand(registry))
        );
        BoostrapPlugin.registerCommand(Orphans.path("bounty").handler(
                new BountyContributeCommand(
                        currenciesRegistry,
                        bountyManager,
                        currencyName,
                        this.getComponentLogger()
                ))
        );

        Bukkit.getPluginManager().registerEvents(
                new IdentityLogInListener(registry),
                this
        );
        Bukkit.getPluginManager().registerEvents(
                new PlayerDeathListener(
                        identityRegistry,
                        bountyManager
                ),
                this
        );

        natsDispatcher.subscribe(
                new BountyContributeNotificationIncomingMessageListener(
                        identityRegistry,
                        bountyManager
                ),
                BountyContributeNotification.parser(),
                BountyEntry.CONTRIBUTE_NOTIFICATION_TOPIC
        );
        natsDispatcher.subscribe(
                new CompleteBountyNotificationIncomingMessageListener(
                        identityRegistry,
                        bountyManager
                ),
                CompleteBountyNotification.parser(),
                BountyEntry.COMPLETE_NOTIFICATION_TOPIC
        );
    }
}
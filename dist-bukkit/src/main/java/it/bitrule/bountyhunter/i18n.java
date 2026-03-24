package it.bitrule.bountyhunter;

import it.unimi.dsi.fastutil.Pair;
import lombok.NonNull;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.plugin.java.JavaPlugin;
import org.intellij.lang.annotations.RegExp;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public enum i18n {

    NO_ENOUGH_BALANCE("no.enough.balance", "recipient", "input"),
    SUCCESSFULLY_CONTRIBUTED("successfully.contributed", "recipient", "amount", "total_amount"),
    // The player is the name who added the bounty
    // The recipient is the name of the bounty hunter
    // The amount is the amount added to the bounty
    // The total_amount is the total amount of the bounty
    BROADCAST_NEW_CONTRIBUTION("broadcast.new.contribution", "player", "recipient", "amount", "total_amount"),
    GUI_TITLE("gui.title", "current_page", "total_pages"),
    GUI_ENTRY_DISPLAY_NAME("gui.entry.display.name", "name"),
    GUI_ENTRY_LORE("gui.entry.lore", "total_bounty"),
    ;

    private final static @NonNull Function<String, Component> NO_PATH = path -> Component.text("<Missing key '", NamedTextColor.WHITE)
            .append(Component.text(path, NamedTextColor.GREEN))
            .append(Component.text("'>", NamedTextColor.WHITE));

    private final @NonNull List<Component> component = new ArrayList<>();

    private final @NonNull String path;
    private final @NonNull String[] params;

    i18n(final @NonNull String path, final @NonNull String... params) {
        this.path = path;
        this.params = params;
    }

    /**
     * Builds the path as many components with the given replacements.
     * @param replacements the replacements to be used in the message
     * @return a list of components built from the path with the given replacements
     */
    public @NonNull List<Component> buildMany(@NonNull Object... replacements) {
        if (this.component.isEmpty()) {
            throw new IllegalStateException("The component is not initialized");
        }

        final Pair<Map<String, Object>, String> entryReplacements = this.wrapReplacements(replacements);
        return this.component.stream()
                .map(component ->
                        this.internalBuild(entryReplacements.first(), entryReplacements.second(), component)
                )
                .collect(Collectors.toList());
    }

    public @NonNull Component build(@NonNull Object@NonNull... replacements) {
        if (this.component.isEmpty()) {
            throw new IllegalStateException("The component is not initialized");
        }

        final Pair<Map<String, Object>, String> entryReplacements = this.wrapReplacements(replacements);
        return this.internalBuild(
                entryReplacements.first(),
                entryReplacements.second(),
                this.component.getFirst()
        );
    }

    private @NonNull Component internalBuild(
            final @NonNull Map<String, Object> replacements,
            @RegExp final @NonNull String regexPattern,
            final @NonNull Component component
    ) {
        return component.replaceText(builder -> builder.match(regexPattern)
                .replacement((match, ignored) -> {
                    final String group = match.group(1);
                    if (group == null || group.isBlank()) {
                        throw new IllegalStateException("The placeholder regex pattern matched an empty group");
                    }

                    final Object replacement = replacements.get(group);
                    if (replacement == null) {
                        throw new IllegalStateException("Could not find replacement for placeholder " + group);
                    }

                    if (replacement instanceof Component) return (Component) replacement;

                    return Component.text(replacement.toString());
                })
        );
    }

    private @NonNull Pair<Map<String, Object>, String> wrapReplacements(
            final @NonNull Object@NonNull... replacements
    ) {
        final Map<String, Object> replacementsMap = new java.util.HashMap<>();
        final StringBuilder regexPatternBuilder = new StringBuilder("\\{\\$(");

        for (int i = 0; i < replacements.length; i++) {
            if (i > 0) {
                regexPatternBuilder.append("|");
            }

            final String param = this.params[i];
            if (param.isBlank()) {
                throw new IllegalStateException("Could not find the param");
            }
            regexPatternBuilder.append(Pattern.quote(param));
            replacementsMap.put(param, replacements[i]);
        }

        return Pair.of(replacementsMap, regexPatternBuilder.append(")\\}").toString());
    }

    /**
     * This method is used to adjust the messages.yml file that is used in the plugin.
     * @param owner the owner of the plugin
     * @param path the path of the file
     */
    public static void adjust(final @NonNull JavaPlugin owner, final @NonNull String path) {
        final File file = new File(owner.getDataFolder(), path);
        if (!file.exists()) {
            owner.saveResource(path, true);
        }

        if (!file.exists()) {
            throw new IllegalStateException("The file " + file.getAbsolutePath() + " does not exist");
        }

        try (final InputStream inputStream = new FileInputStream(file)) {
            final Properties properties = new Properties();
            properties.load(inputStream);

            for (final i18n asset : values()) {
                final String output = properties.getProperty(asset.path);
                if (output == null || output.isBlank()) {
                    asset.component.add(NO_PATH.apply(asset.path));
                    continue;
                }

                final String[] split = output.split("\n");
                for (final String line : split) {
                    asset.component.add(MiniMessage.miniMessage().deserialize(line));
                }
            }
        } catch (final Exception ex) {
            throw new IllegalStateException("Could not load the file " + file.getAbsolutePath(), ex);
        }
    }
}
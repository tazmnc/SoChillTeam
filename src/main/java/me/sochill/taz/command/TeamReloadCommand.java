package me.sochill.taz.command;

import me.sochill.taz.SoChillTeamPlugin;
import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.SoundConfig;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * /teamreload command reloading settings, database config, sounds, language, and all 13 menus.
 */
public final class TeamReloadCommand implements CommandExecutor {

    private final SoChillTeamPlugin plugin;
    private final LanguageConfig language;
    private final SoundConfig sounds;

    public TeamReloadCommand(SoChillTeamPlugin plugin, LanguageConfig language, SoundConfig sounds) {
        this.plugin = plugin;
        this.language = language;
        this.sounds = sounds;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!TeamAdminCommand.hasAdminPerm(sender)) {
            language.send(sender, "info-no-perm");
            if (sender instanceof Player p) sounds.play(p, "error");
            return true;
        }
        plugin.reloadAll();
        language.send(sender, "info-reloaded");
        if (sender instanceof Player p) {
            sounds.play(p, "success-admin");
        }
        return true;
    }
}

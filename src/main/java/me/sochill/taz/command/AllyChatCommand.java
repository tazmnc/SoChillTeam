package me.sochill.taz.command;

import me.sochill.taz.config.LanguageConfig;
import me.sochill.taz.config.SettingsConfig;
import me.sochill.taz.config.SoundConfig;
import me.sochill.taz.model.Team;
import me.sochill.taz.service.TeamManager;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * /allychat command: toggles ally chat mode when called with no args, or sends one message.
 */
public final class AllyChatCommand implements CommandExecutor {

    private final TeamManager teamManager;
    private final SettingsConfig settings;
    private final LanguageConfig language;
    private final SoundConfig sounds;

    public AllyChatCommand(TeamManager teamManager, SettingsConfig settings, LanguageConfig language, SoundConfig sounds) {
        this.teamManager = teamManager;
        this.settings = settings;
        this.language = language;
        this.sounds = sounds;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (!settings.isEnableAlly()) {
            language.send(player, "error-feature-disabled");
            sounds.play(player, "error");
            return true;
        }
        Optional<Team> opt = teamManager.getTeamByPlayer(player);
        if (opt.isEmpty()) {
            language.send(player, "error-no-team");
            sounds.play(player, "error");
            return true;
        }
        if (opt.get().getAllies().isEmpty()) {
            language.send(player, "error-no-allies");
            sounds.play(player, "error");
            return true;
        }
        if (args.length == 0) {
            teamManager.toggleAllyChat(player);
            return true;
        }
        teamManager.sendAllyChat(player, opt.get(), String.join(" ", args));
        return true;
    }
}

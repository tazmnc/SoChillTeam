package me.sochill.taz.command;

import me.sochill.taz.config.LanguageConfig;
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
 * /teamchat command: toggles team chat mode when called with no args, or sends one message.
 */
public final class TeamChatCommand implements CommandExecutor {

    private final TeamManager teamManager;
    private final LanguageConfig language;
    private final SoundConfig sounds;

    public TeamChatCommand(TeamManager teamManager, LanguageConfig language, SoundConfig sounds) {
        this.teamManager = teamManager;
        this.language = language;
        this.sounds = sounds;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        Optional<Team> opt = teamManager.getTeamByPlayer(player);
        if (opt.isEmpty()) {
            language.send(player, "error-no-team");
            sounds.play(player, "error");
            return true;
        }
        if (args.length == 0) {
            teamManager.toggleTeamChat(player);
            return true;
        }
        teamManager.sendTeamChat(player, opt.get(), String.join(" ", args));
        return true;
    }
}

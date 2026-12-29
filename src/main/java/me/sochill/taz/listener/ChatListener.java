package me.sochill.taz.listener;

import me.sochill.taz.model.Team;
import me.sochill.taz.service.ChatInputService;
import me.sochill.taz.service.TeamManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import java.util.Optional;

/**
 * Intercepts chat prompts (tag/home/invite/ally) and toggled team/ally chat channels.
 */
@SuppressWarnings("deprecation")
public final class ChatListener implements Listener {

    private final ChatInputService chatInput;
    private final TeamManager teamManager;

    public ChatListener(ChatInputService chatInput, TeamManager teamManager) {
        this.chatInput = chatInput;
        this.teamManager = teamManager;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (chatInput.handleChat(player, event.getMessage())) {
            event.setCancelled(true);
            return;
        }
        if (teamManager.getTeamChatToggled().contains(player.getUniqueId())) {
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isPresent()) {
                event.setCancelled(true);
                teamManager.sendTeamChat(player, opt.get(), event.getMessage());
            } else {
                teamManager.getTeamChatToggled().remove(player.getUniqueId());
            }
            return;
        }
        if (teamManager.getAllyChatToggled().contains(player.getUniqueId())) {
            Optional<Team> opt = teamManager.getTeamByPlayer(player);
            if (opt.isPresent() && !opt.get().getAllies().isEmpty()) {
                event.setCancelled(true);
                teamManager.sendAllyChat(player, opt.get(), event.getMessage());
            } else {
                teamManager.getAllyChatToggled().remove(player.getUniqueId());
            }
        }
    }
}

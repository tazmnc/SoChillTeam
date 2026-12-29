package me.sochill.taz.storage;

import me.sochill.taz.model.Team;
import me.sochill.taz.model.UserData;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence contract for teams, members, homes, allies, shared enderchests, and player statistics.
 */
public interface StorageProvider {

    void init() throws Exception;

    void close();

    Map<UUID, Team> loadAllTeams() throws Exception;

    void saveTeam(Team team) throws Exception;

    void deleteTeam(UUID teamUuid) throws Exception;

    void saveEnderchest(UUID teamUuid, String base64Data) throws Exception;

    Map<UUID, UserData> loadAllUsers() throws Exception;

    Optional<UserData> loadUser(UUID uuid) throws Exception;

    void saveUser(UserData user) throws Exception;
}

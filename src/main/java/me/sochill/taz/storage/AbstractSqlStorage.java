package me.sochill.taz.storage;

import com.zaxxer.hikari.HikariDataSource;
import me.sochill.taz.api.enums.CustomStatistics;
import me.sochill.taz.model.Role;
import me.sochill.taz.model.Team;
import me.sochill.taz.model.TeamHome;
import me.sochill.taz.model.TeamMember;
import me.sochill.taz.model.UserData;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Shared JDBC schema and transactional CRUD logic for SQLite and MySQL backends.
 */
public abstract class AbstractSqlStorage implements StorageProvider {

    protected final Function<String, Role> roleResolver;
    protected HikariDataSource dataSource;

    protected AbstractSqlStorage(Function<String, Role> roleResolver) {
        this.roleResolver = roleResolver;
    }

    protected abstract HikariDataSource createDataSource() throws Exception;

    protected abstract boolean isSqlite();

    @Override
    public void init() throws Exception {
        this.dataSource = createDataSource();
        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS sochill_teams (
                        team_uuid VARCHAR(36) PRIMARY KEY,
                        owner_uuid VARCHAR(36) NOT NULL,
                        owner_name VARCHAR(64) NOT NULL,
                        tag VARCHAR(64) NOT NULL,
                        color_key VARCHAR(64) NOT NULL,
                        bank_balance DOUBLE NOT NULL DEFAULT 0,
                        friendly_fire INT NOT NULL DEFAULT 1,
                        max_homes INT NOT NULL DEFAULT 3,
                        last_tag_change BIGINT NOT NULL DEFAULT 0,
                        enderchest TEXT NOT NULL
                    )
                    """);
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS sochill_members (
                        team_uuid VARCHAR(36) NOT NULL,
                        player_uuid VARCHAR(36) NOT NULL,
                        username VARCHAR(64) NOT NULL,
                        role_key VARCHAR(64) NOT NULL,
                        PRIMARY KEY (team_uuid, player_uuid)
                    )
                    """);
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS sochill_homes (
                        team_uuid VARCHAR(36) NOT NULL,
                        home_name VARCHAR(64) NOT NULL,
                        world_name VARCHAR(128) NOT NULL,
                        x DOUBLE NOT NULL,
                        y DOUBLE NOT NULL,
                        z DOUBLE NOT NULL,
                        yaw REAL NOT NULL,
                        pitch REAL NOT NULL,
                        PRIMARY KEY (team_uuid, home_name)
                    )
                    """);
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS sochill_allies (
                        team_uuid VARCHAR(36) NOT NULL,
                        ally_uuid VARCHAR(36) NOT NULL,
                        PRIMARY KEY (team_uuid, ally_uuid)
                    )
                    """);
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS sochill_users (
                        player_uuid VARCHAR(36) PRIMARY KEY,
                        username VARCHAR(64) NOT NULL,
                        team_uuid VARCHAR(36),
                        kills INT NOT NULL DEFAULT 0,
                        deaths INT NOT NULL DEFAULT 0,
                        blocks_broken INT NOT NULL DEFAULT 0,
                        blocks_placed INT NOT NULL DEFAULT 0,
                        mobs_killed INT NOT NULL DEFAULT 0,
                        level INT NOT NULL DEFAULT 0
                    )
                    """);
        }
    }

    @Override
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    @Override
    public Map<UUID, Team> loadAllTeams() throws Exception {
        Map<UUID, Team> teams = new HashMap<>();
        try (Connection conn = dataSource.getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT team_uuid, owner_uuid, owner_name, tag, color_key, bank_balance, friendly_fire, max_homes, last_tag_change, enderchest FROM sochill_teams");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID teamId = UUID.fromString(rs.getString("team_uuid"));
                    UUID ownerId = UUID.fromString(rs.getString("owner_uuid"));
                    Team team = new Team(
                            teamId,
                            ownerId,
                            rs.getString("owner_name"),
                            rs.getString("tag"),
                            rs.getInt("friendly_fire") != 0,
                            rs.getInt("max_homes")
                    );
                    team.setColorKey(rs.getString("color_key"));
                    team.setBankBalance(rs.getDouble("bank_balance"));
                    team.setLastTagChangeMillis(rs.getLong("last_tag_change"));
                    team.setEnderchestBase64(rs.getString("enderchest"));
                    teams.put(teamId, team);
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT team_uuid, player_uuid, username, role_key FROM sochill_members");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Team team = teams.get(UUID.fromString(rs.getString("team_uuid")));
                    if (team == null) continue;
                    UUID playerId = UUID.fromString(rs.getString("player_uuid"));
                    Role role = roleResolver.apply(rs.getString("role_key"));
                    team.getMembers().put(playerId, new TeamMember(playerId, rs.getString("username"), role));
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT team_uuid, home_name, world_name, x, y, z, yaw, pitch FROM sochill_homes");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Team team = teams.get(UUID.fromString(rs.getString("team_uuid")));
                    if (team == null) continue;
                    team.addHome(new TeamHome(
                            rs.getString("home_name"),
                            rs.getString("world_name"),
                            rs.getDouble("x"),
                            rs.getDouble("y"),
                            rs.getDouble("z"),
                            rs.getFloat("yaw"),
                            rs.getFloat("pitch")
                    ));
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT team_uuid, ally_uuid FROM sochill_allies");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID teamId = UUID.fromString(rs.getString("team_uuid"));
                    UUID allyId = UUID.fromString(rs.getString("ally_uuid"));
                    Team team = teams.get(teamId);
                    if (team != null && teams.containsKey(allyId)) {
                        team.getAllies().add(allyId);
                    }
                }
            }
        }
        return teams;
    }

    @Override
    public void saveTeam(Team team) throws Exception {
        String teamUpsert = isSqlite()
                ? """
                  INSERT INTO sochill_teams (team_uuid, owner_uuid, owner_name, tag, color_key, bank_balance, friendly_fire, max_homes, last_tag_change, enderchest)
                  VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                  ON CONFLICT(team_uuid) DO UPDATE SET
                    owner_uuid=excluded.owner_uuid, owner_name=excluded.owner_name, tag=excluded.tag,
                    color_key=excluded.color_key, bank_balance=excluded.bank_balance, friendly_fire=excluded.friendly_fire,
                    max_homes=excluded.max_homes, last_tag_change=excluded.last_tag_change, enderchest=excluded.enderchest
                  """
                : """
                  INSERT INTO sochill_teams (team_uuid, owner_uuid, owner_name, tag, color_key, bank_balance, friendly_fire, max_homes, last_tag_change, enderchest)
                  VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                  ON DUPLICATE KEY UPDATE
                    owner_uuid=VALUES(owner_uuid), owner_name=VALUES(owner_name), tag=VALUES(tag),
                    color_key=VALUES(color_key), bank_balance=VALUES(bank_balance), friendly_fire=VALUES(friendly_fire),
                    max_homes=VALUES(max_homes), last_tag_change=VALUES(last_tag_change), enderchest=VALUES(enderchest)
                  """;

        try (Connection conn = dataSource.getConnection()) {
            boolean prevAuto = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(teamUpsert)) {
                    ps.setString(1, team.getTeamUuid().toString());
                    ps.setString(2, team.getOwnerUuid().toString());
                    ps.setString(3, team.getOwnerName());
                    ps.setString(4, team.getTag());
                    ps.setString(5, team.getColorKey());
                    ps.setDouble(6, team.getBankBalance());
                    ps.setInt(7, team.isFriendlyFireEnabled() ? 1 : 0);
                    ps.setInt(8, team.getMaxHomes());
                    ps.setLong(9, team.getLastTagChangeMillis());
                    ps.setString(10, team.getEnderchestBase64());
                    ps.executeUpdate();
                }

                replaceMembers(conn, team);
                replaceHomes(conn, team);
                replaceAllies(conn, team);

                conn.commit();
            } catch (Exception ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prevAuto);
            }
        }
    }

    private void replaceMembers(Connection conn, Team team) throws SQLException {
        String tid = team.getTeamUuid().toString();
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM sochill_members WHERE team_uuid = ?")) {
            del.setString(1, tid);
            del.executeUpdate();
        }
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO sochill_members (team_uuid, player_uuid, username, role_key) VALUES (?, ?, ?, ?)")) {
            for (TeamMember member : team.getMembers().values()) {
                ins.setString(1, tid);
                ins.setString(2, member.getUuid().toString());
                ins.setString(3, member.getUsername());
                ins.setString(4, member.getRole() != null ? member.getRole().getKey() : "member");
                ins.addBatch();
            }
            ins.executeBatch();
        }
    }

    private void replaceHomes(Connection conn, Team team) throws SQLException {
        String tid = team.getTeamUuid().toString();
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM sochill_homes WHERE team_uuid = ?")) {
            del.setString(1, tid);
            del.executeUpdate();
        }
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO sochill_homes (team_uuid, home_name, world_name, x, y, z, yaw, pitch) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            for (TeamHome home : team.getHomes().values()) {
                ins.setString(1, tid);
                ins.setString(2, home.name());
                ins.setString(3, home.worldName());
                ins.setDouble(4, home.x());
                ins.setDouble(5, home.y());
                ins.setDouble(6, home.z());
                ins.setFloat(7, home.yaw());
                ins.setFloat(8, home.pitch());
                ins.addBatch();
            }
            ins.executeBatch();
        }
    }

    private void replaceAllies(Connection conn, Team team) throws SQLException {
        String tid = team.getTeamUuid().toString();
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM sochill_allies WHERE team_uuid = ?")) {
            del.setString(1, tid);
            del.executeUpdate();
        }
        try (PreparedStatement ins = conn.prepareStatement(
                "INSERT INTO sochill_allies (team_uuid, ally_uuid) VALUES (?, ?)")) {
            for (UUID ally : team.getAllies()) {
                ins.setString(1, tid);
                ins.setString(2, ally.toString());
                ins.addBatch();
            }
            ins.executeBatch();
        }
    }

    @Override
    public void deleteTeam(UUID teamUuid) throws Exception {
        String tid = teamUuid.toString();
        try (Connection conn = dataSource.getConnection()) {
            boolean prevAuto = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM sochill_allies WHERE team_uuid = ? OR ally_uuid = ?")) {
                    ps.setString(1, tid);
                    ps.setString(2, tid);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM sochill_homes WHERE team_uuid = ?")) {
                    ps.setString(1, tid);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM sochill_members WHERE team_uuid = ?")) {
                    ps.setString(1, tid);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("UPDATE sochill_users SET team_uuid = NULL WHERE team_uuid = ?")) {
                    ps.setString(1, tid);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM sochill_teams WHERE team_uuid = ?")) {
                    ps.setString(1, tid);
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (Exception ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prevAuto);
            }
        }
    }

    @Override
    public void saveEnderchest(UUID teamUuid, String base64Data) throws Exception {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("UPDATE sochill_teams SET enderchest = ? WHERE team_uuid = ?")) {
            ps.setString(1, base64Data == null ? "" : base64Data);
            ps.setString(2, teamUuid.toString());
            ps.executeUpdate();
        }
    }

    @Override
    public Map<UUID, UserData> loadAllUsers() throws Exception {
        Map<UUID, UserData> map = new HashMap<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT player_uuid, username, team_uuid, kills, deaths, blocks_broken, blocks_placed, mobs_killed, level FROM sochill_users");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                UserData user = readUser(rs);
                map.put(user.getUuid(), user);
            }
        }
        return map;
    }

    @Override
    public Optional<UserData> loadUser(UUID uuid) throws Exception {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT player_uuid, username, team_uuid, kills, deaths, blocks_broken, blocks_placed, mobs_killed, level FROM sochill_users WHERE player_uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(readUser(rs));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public void saveUser(UserData user) throws Exception {
        String sql = isSqlite()
                ? """
                  INSERT INTO sochill_users (player_uuid, username, team_uuid, kills, deaths, blocks_broken, blocks_placed, mobs_killed, level)
                  VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                  ON CONFLICT(player_uuid) DO UPDATE SET
                    username=excluded.username, team_uuid=excluded.team_uuid, kills=excluded.kills, deaths=excluded.deaths,
                    blocks_broken=excluded.blocks_broken, blocks_placed=excluded.blocks_placed, mobs_killed=excluded.mobs_killed, level=excluded.level
                  """
                : """
                  INSERT INTO sochill_users (player_uuid, username, team_uuid, kills, deaths, blocks_broken, blocks_placed, mobs_killed, level)
                  VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                  ON DUPLICATE KEY UPDATE
                    username=VALUES(username), team_uuid=VALUES(team_uuid), kills=VALUES(kills), deaths=VALUES(deaths),
                    blocks_broken=VALUES(blocks_broken), blocks_placed=VALUES(blocks_placed), mobs_killed=VALUES(mobs_killed), level=VALUES(level)
                  """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user.getUuid().toString());
            ps.setString(2, user.getUsername());
            ps.setString(3, user.getTeamUuid() != null ? user.getTeamUuid().toString() : null);
            ps.setInt(4, user.getStat(CustomStatistics.KILLS));
            ps.setInt(5, user.getStat(CustomStatistics.DEATHS));
            ps.setInt(6, user.getStat(CustomStatistics.BLOCKS_BROKEN));
            ps.setInt(7, user.getStat(CustomStatistics.BLOCKS_PLACED));
            ps.setInt(8, user.getStat(CustomStatistics.MOBS_KILLED));
            ps.setInt(9, user.getStat(CustomStatistics.LEVEL));
            ps.executeUpdate();
        }
    }

    private UserData readUser(ResultSet rs) throws SQLException {
        UUID uuid = UUID.fromString(rs.getString("player_uuid"));
        UserData user = new UserData(uuid, rs.getString("username"));
        String teamStr = rs.getString("team_uuid");
        if (teamStr != null && !teamStr.isBlank()) {
            user.setTeamUuid(UUID.fromString(teamStr));
        }
        user.setStat(CustomStatistics.KILLS, rs.getInt("kills"));
        user.setStat(CustomStatistics.DEATHS, rs.getInt("deaths"));
        user.setStat(CustomStatistics.BLOCKS_BROKEN, rs.getInt("blocks_broken"));
        user.setStat(CustomStatistics.BLOCKS_PLACED, rs.getInt("blocks_placed"));
        user.setStat(CustomStatistics.MOBS_KILLED, rs.getInt("mobs_killed"));
        user.setStat(CustomStatistics.LEVEL, rs.getInt("level"));
        return user;
    }
}

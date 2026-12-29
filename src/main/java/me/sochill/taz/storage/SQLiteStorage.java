package me.sochill.taz.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import me.sochill.taz.model.Role;

import java.io.File;
import java.util.function.Function;

/**
 * SQLite backend backed by a single-connection WAL-mode HikariCP pool.
 */
public final class SQLiteStorage extends AbstractSqlStorage {

    private final File dbFile;

    public SQLiteStorage(File dbFile, Function<String, Role> roleResolver) {
        super(roleResolver);
        this.dbFile = dbFile;
    }

    @Override
    protected HikariDataSource createDataSource() throws Exception {
        File parent = dbFile.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        HikariConfig config = new HikariConfig();
        config.setPoolName("SoChillTeam-SQLite");
        config.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
        config.setDriverClassName("org.sqlite.JDBC");
        config.setMaximumPoolSize(1);
        config.setConnectionInitSql("PRAGMA journal_mode=WAL; PRAGMA foreign_keys=ON;");
        return new HikariDataSource(config);
    }

    @Override
    protected boolean isSqlite() {
        return true;
    }
}

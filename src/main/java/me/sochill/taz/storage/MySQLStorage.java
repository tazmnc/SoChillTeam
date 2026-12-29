package me.sochill.taz.storage;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import me.sochill.taz.config.DatabaseConfig;
import me.sochill.taz.model.Role;

import java.util.function.Function;

/**
 * MySQL backend backed by HikariCP with prepared statement caching.
 */
public final class MySQLStorage extends AbstractSqlStorage {

    private final DatabaseConfig dbConfig;

    public MySQLStorage(DatabaseConfig dbConfig, Function<String, Role> roleResolver) {
        super(roleResolver);
        this.dbConfig = dbConfig;
    }

    @Override
    protected HikariDataSource createDataSource() {
        HikariConfig config = new HikariConfig();
        config.setPoolName("SoChillTeam-MySQL");
        config.setJdbcUrl("jdbc:mysql://" + dbConfig.getHost() + ":" + dbConfig.getPort() + "/" + dbConfig.getDatabase()
                + "?useSSL=" + dbConfig.isUseSsl() + "&characterEncoding=utf8&useUnicode=true");
        config.setUsername(dbConfig.getUser());
        config.setPassword(dbConfig.getPassword());
        config.setMaximumPoolSize(dbConfig.getMaxPool());
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        return new HikariDataSource(config);
    }

    @Override
    protected boolean isSqlite() {
        return false;
    }
}

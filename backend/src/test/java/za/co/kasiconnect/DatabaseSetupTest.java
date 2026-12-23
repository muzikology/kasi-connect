package za.co.kasiconnect;

import java.sql.SQLException;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class DatabaseSetupTest {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PostgreSQLContainer postgres;

    @Test
    void startupAppliesTheFirstMigration() {
        assertThat(jdbc.queryForList("SELECT version FROM flyway_schema_history WHERE success", String.class))
                .contains("1");
    }

    @Test
    void migrationsCreateBothExtensionsOnAnEmptyDatabase() throws SQLException {
        // The image preinstalls PostGIS in its default database, so start from template0.
        jdbc.execute("CREATE DATABASE empty_db TEMPLATE template0");
        String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/empty_db");

        var dataSource = new SingleConnectionDataSource(url, postgres.getUsername(), postgres.getPassword(), true);
        try {
            var empty = new JdbcTemplate(dataSource);
            assertThat(extensions(empty)).doesNotContain("postgis", "pg_trgm");

            Flyway.configure().dataSource(url, postgres.getUsername(), postgres.getPassword()).load().migrate();

            assertThat(extensions(empty)).contains("postgis", "pg_trgm");
        } finally {
            dataSource.destroy();
        }
    }

    private static java.util.List<String> extensions(JdbcTemplate template) {
        return template.queryForList("SELECT extname FROM pg_extension", String.class);
    }
}

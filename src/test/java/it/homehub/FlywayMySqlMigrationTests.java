package it.homehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.Path;

import it.homehub.core.security.AdminAccountBootstrapper;
import org.springframework.boot.DefaultApplicationArguments;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

@Testcontainers(disabledWithoutDocker = true)
class FlywayMySqlMigrationTests {

	private static final String MIGRATION_PASSWORD = "migrate'\\password";

	@Container
	private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
			.withDatabaseName("homehub")
			.withUsername("homehub_test")
			.withPassword("test-password");

	@Test
	void flywayUsesMigrationAccountAndRuntimeAccountCannotExecuteDdl() throws Exception {
		MYSQL.copyFileToContainer(
				MountableFile.forHostPath(Paths.get(
						System.getProperty("user.dir"),
						"docker",
						"mysql",
						"01-provision-users.sh").toAbsolutePath()),
				"/tmp/01-provision-users.sh");
		var provisionResult = MYSQL.execInContainer(
				"bash",
				"-lc",
				"MYSQL_DATABASE=homehub MYSQL_ROOT_PASSWORD=test-password MYSQL_USER=homehub_test MYSQL_PASSWORD=test-password HOMEHUB_MIGRATION_USER=homehub_migrator HOMEHUB_MIGRATION_PASSWORD="
						+ shellQuote(MIGRATION_PASSWORD)
						+ " bash /tmp/01-provision-users.sh");
		assertEquals(0, provisionResult.getExitCode(), provisionResult.getStderr());

		Flyway.configure()
				.dataSource(MYSQL.getJdbcUrl(), "homehub_migrator", MIGRATION_PASSWORD)
				.locations("classpath:db/migration")
				.load()
				.migrate();

		JdbcTemplate migrationJdbcTemplate = new JdbcTemplate(new DriverManagerDataSource(
				MYSQL.getJdbcUrl(),
				"homehub_migrator",
				MIGRATION_PASSWORD));
		assertEquals(5, migrationJdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE",
				Integer.class));
		assertEquals(0, migrationJdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_board_notes",
				Integer.class));
		assertEquals(0, migrationJdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_task_occurrences",
				Integer.class));
		assertEquals(0, migrationJdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM shopping_list_items",
				Integer.class));
		assertEquals(3, migrationJdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles", Integer.class));
		assertEquals(12, migrationJdbcTemplate.queryForObject("SELECT COUNT(*) FROM permissions", Integer.class));
		assertEquals(12, migrationJdbcTemplate.queryForObject("SELECT COUNT(*) FROM modules", Integer.class));

		JdbcTemplate runtimeJdbcTemplate = new JdbcTemplate(new DriverManagerDataSource(
				MYSQL.getJdbcUrl(),
				MYSQL.getUsername(),
				MYSQL.getPassword()));
		AdminAccountBootstrapper bootstrapper = new AdminAccountBootstrapper(
				runtimeJdbcTemplate,
				new BCryptPasswordEncoder(),
				"bootstrap-admin",
				"test-admin-password");
		bootstrapper.run(new DefaultApplicationArguments(new String[0]));
		assertNotNull(runtimeJdbcTemplate.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				Long.class,
				"bootstrap-admin"));
		assertEquals(1, runtimeJdbcTemplate.queryForObject("""
				SELECT COUNT(*)
				FROM users u
				JOIN user_roles ur ON ur.user_id = u.id
				JOIN roles r ON r.id = ur.role_id
				WHERE u.username = ? AND r.code = 'ADMIN'
				""", Integer.class, "bootstrap-admin"));
		bootstrapper.run(new DefaultApplicationArguments(new String[0]));
		assertEquals(1, runtimeJdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM users WHERE username = ?",
				Integer.class,
				"bootstrap-admin"));

		runtimeJdbcTemplate.update(
				"INSERT INTO users (username, display_name, password_hash) VALUES (?, ?, ?)",
				"runtime-test",
				"Runtime test",
				"not-a-real-password");
		assertEquals(1, runtimeJdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM users WHERE username = ?",
				Integer.class,
				"runtime-test"));
		assertEquals(Boolean.FALSE, runtimeJdbcTemplate.queryForObject(
				"SELECT must_change_password FROM users WHERE username = ?",
				Boolean.class,
				"runtime-test"));
		runtimeJdbcTemplate.update(
				"UPDATE users SET display_name = ? WHERE username = ?",
				"Updated runtime test",
				"runtime-test");

		String manualSql = Files.readString(
				Paths.get(System.getProperty("user.dir"), "init-mysql.sql"),
				StandardCharsets.UTF_8)
				.replace("<CHANGE_ME_APP_PASSWORD>", "test-password")
				.replace("<CHANGE_ME_MIGRATION_PASSWORD>", "migrate-password");
		Path manualSqlFile = Files.createTempFile("homehub-init-mysql", ".sql");
		try {
			Files.writeString(manualSqlFile, manualSql, StandardCharsets.UTF_8);
			MYSQL.copyFileToContainer(
					MountableFile.forHostPath(manualSqlFile),
					"/tmp/init-mysql.sql");
			var upgradeResult = MYSQL.execInContainer(
					"bash",
					"-lc",
					"mysql --protocol=socket -uroot -p'test-password' < /tmp/init-mysql.sql");
			assertEquals(0, upgradeResult.getExitCode(), upgradeResult.getStderr());
		}
		finally {
			Files.deleteIfExists(manualSqlFile);
		}

		assertEquals(1, runtimeJdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM users WHERE username = ?",
				Integer.class,
				"runtime-test"));
		runtimeJdbcTemplate.update("DELETE FROM users WHERE username = ?", "runtime-test");
		assertThrows(
				DataAccessException.class,
				() -> runtimeJdbcTemplate.execute("CREATE TABLE runtime_ddl_denied (id INT)"));
		Flyway.configure()
				.dataSource(MYSQL.getJdbcUrl(), "homehub_migrator", "migrate-password")
				.locations("classpath:db/migration")
				.load()
				.migrate();
	}

	private static String shellQuote(String value) {
		return "'" + value.replace("'", "'\\''") + "'";
	}
}

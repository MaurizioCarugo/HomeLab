package it.maurizioc.HomeLab;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class FlywayMySqlMigrationTests {

	@Container
	private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
			.withDatabaseName("homehub")
			.withUsername("homehub_test")
			.withPassword("test-password");

	@Test
	void flywayCreatesCoreSchemaAndSeedsRolesAndPermissions() {
		Flyway.configure()
				.dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
				.locations("classpath:db/migration")
				.load()
				.migrate();

		JdbcTemplate jdbcTemplate = new JdbcTemplate(new DriverManagerDataSource(
				MYSQL.getJdbcUrl(),
				MYSQL.getUsername(),
				MYSQL.getPassword()));

		assertEquals(3, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM roles", Integer.class));
		assertEquals(12, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM permissions", Integer.class));
		assertEquals(12, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM modules", Integer.class));
	}
}

package it.homehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import it.homehub.core.security.AdminAccountBootstrapper;

class AdminAccountBootstrapperTests {

	private JdbcTemplate jdbcTemplate;
	private PasswordEncoder passwordEncoder;

	@BeforeEach
	void setUp() {
		DriverManagerDataSource dataSource = new DriverManagerDataSource(
				"jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
				"sa",
				"");
		jdbcTemplate = new JdbcTemplate(dataSource);
		jdbcTemplate.execute("""
				CREATE TABLE users (
					id BIGINT AUTO_INCREMENT PRIMARY KEY,
					username VARCHAR(64) NOT NULL UNIQUE,
					display_name VARCHAR(100) NOT NULL,
					password_hash VARCHAR(255) NOT NULL,
					enabled BOOLEAN NOT NULL DEFAULT TRUE,
					account_locked BOOLEAN NOT NULL DEFAULT FALSE,
					must_change_password BOOLEAN NOT NULL DEFAULT FALSE
				)
				""");
		jdbcTemplate.execute("""
				CREATE TABLE roles (
					id BIGINT AUTO_INCREMENT PRIMARY KEY,
					code VARCHAR(50) NOT NULL UNIQUE,
					name VARCHAR(100) NOT NULL
				)
				""");
		jdbcTemplate.execute("""
				CREATE TABLE user_roles (
					user_id BIGINT NOT NULL,
					role_id BIGINT NOT NULL,
					PRIMARY KEY (user_id, role_id)
				)
				""");
		jdbcTemplate.update("INSERT INTO roles (code, name) VALUES ('ADMIN', 'Amministratore')");
		passwordEncoder = new BCryptPasswordEncoder();
	}

	@Test
	void createsHashedAdminAndDoesNotDuplicateIt() throws Exception {
		bootstrapper("initial-admin", "change-this-password").run(new DefaultApplicationArguments());
		bootstrapper("", "").run(new DefaultApplicationArguments());

		assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
		assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM user_roles", Integer.class));
		assertEquals(true, jdbcTemplate.queryForObject(
				"SELECT must_change_password FROM users WHERE username = ?",
				Boolean.class,
				"initial-admin"));
		String passwordHash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM users WHERE username = ?",
				String.class,
				"initial-admin");
		assertNotEquals("change-this-password", passwordHash);
		assertTrue(passwordEncoder.matches("change-this-password", passwordHash));
	}

	@Test
	void failsClearlyWhenNoAdminOrBootstrapCredentialsExist() {
		IllegalStateException exception = assertThrows(
				IllegalStateException.class,
				() -> bootstrapper("", "").run(new DefaultApplicationArguments()));

		assertTrue(exception.getMessage().contains("HOMEHUB_BOOTSTRAP_ADMIN_USERNAME"));
		assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
	}

	@Test
	void refusesToPromoteAnExistingNonAdminUsername() {
		jdbcTemplate.update(
				"INSERT INTO users (username, display_name, password_hash) VALUES (?, ?, ?)",
				"existing-member",
				"Membro esistente",
				"already-hashed");

		assertThrows(
				IllegalStateException.class,
				() -> bootstrapper("existing-member", "new-password").run(new DefaultApplicationArguments()));
		assertEquals(1, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
		assertEquals(0, jdbcTemplate.queryForObject("SELECT COUNT(*) FROM user_roles", Integer.class));
	}

	private AdminAccountBootstrapper bootstrapper(String username, String password) {
		return new AdminAccountBootstrapper(jdbcTemplate, passwordEncoder, username, password);
	}
}

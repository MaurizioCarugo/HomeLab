package it.homehub.core.security;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class AdminAccountBootstrapper implements ApplicationRunner {

	private final JdbcTemplate jdbcTemplate;
	private final PasswordEncoder passwordEncoder;
	private final String username;
	private final String password;

	public AdminAccountBootstrapper(
			JdbcTemplate jdbcTemplate,
			PasswordEncoder passwordEncoder,
			@Value("${homehub.bootstrap-admin.username:}") String username,
			@Value("${homehub.bootstrap-admin.password:}") String password) {
		this.jdbcTemplate = jdbcTemplate;
		this.passwordEncoder = passwordEncoder;
		this.username = username;
		this.password = password;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		Integer existingAdminCount = jdbcTemplate.queryForObject("""
				SELECT COUNT(*)
				FROM users u
				JOIN user_roles ur ON ur.user_id = u.id
				JOIN roles r ON r.id = ur.role_id
				WHERE r.code = 'ADMIN'
				""", Integer.class);
		if (existingAdminCount != null && existingAdminCount > 0) {
			return;
		}

		if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
			throw new IllegalStateException(
					"No administrator exists. Set HOMEHUB_BOOTSTRAP_ADMIN_USERNAME and HOMEHUB_BOOTSTRAP_ADMIN_PASSWORD to create the initial administrator.");
		}

		Integer usernameCount = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM users WHERE username = ?", Integer.class, username);
		if (usernameCount != null && usernameCount > 0) {
			throw new IllegalStateException(
					"The configured bootstrap username already belongs to a non-administrator account.");
		}

		List<Long> adminRoleIds = jdbcTemplate.query(
				"SELECT id FROM roles WHERE code = 'ADMIN'",
				(resultSet, rowNumber) -> resultSet.getLong("id"));
		if (adminRoleIds.isEmpty()) {
			throw new IllegalStateException("The ADMIN role is missing; verify that Flyway migrations have completed.");
		}

		KeyHolder keyHolder = new GeneratedKeyHolder();
		jdbcTemplate.update(connection -> {
			PreparedStatement statement = connection.prepareStatement("""
					INSERT INTO users (
						username, display_name, password_hash, enabled, account_locked, must_change_password
					)
					VALUES (?, ?, ?, TRUE, FALSE, TRUE)
					""", Statement.RETURN_GENERATED_KEYS);
			statement.setString(1, username);
			statement.setString(2, username);
			statement.setString(3, passwordEncoder.encode(password));
			return statement;
		}, keyHolder);

		Map<String, Object> generatedKeys = keyHolder.getKeys();
		Number userId = generatedKeys == null
				? null
				: generatedKeys.entrySet().stream()
						.filter(entry -> "id".equalsIgnoreCase(entry.getKey())
								|| "generated_key".equalsIgnoreCase(entry.getKey()))
						.map(Map.Entry::getValue)
						.filter(Number.class::isInstance)
						.map(Number.class::cast)
						.findFirst()
						.orElse(null);
		if (userId == null) {
			throw new IllegalStateException("The database did not return an ID for the bootstrap administrator.");
		}
		jdbcTemplate.update(
				"INSERT INTO user_roles (user_id, role_id) VALUES (?, ?)",
				userId.longValue(),
				adminRoleIds.get(0));
	}
}

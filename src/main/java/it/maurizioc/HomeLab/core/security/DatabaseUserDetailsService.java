package it.maurizioc.HomeLab.core.security;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {

	private final JdbcTemplate jdbcTemplate;

	public DatabaseUserDetailsService(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	@Override
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		List<UserRow> users = jdbcTemplate.query("""
				SELECT u.username, u.password_hash, u.enabled, u.account_locked, r.code AS role_code
				FROM users u
				LEFT JOIN user_roles ur ON ur.user_id = u.id
				LEFT JOIN roles r ON r.id = ur.role_id
				WHERE u.username = ?
				""",
				(resultSet, rowNumber) -> new UserRow(
						resultSet.getString("username"),
						resultSet.getString("password_hash"),
						resultSet.getBoolean("enabled"),
						resultSet.getBoolean("account_locked"),
						resultSet.getString("role_code")),
				username);

		if (users.isEmpty()) {
			throw new UsernameNotFoundException("User not found");
		}

		UserRow user = users.get(0);
		List<SimpleGrantedAuthority> authorities = users.stream()
				.map(UserRow::roleCode)
				.filter(roleCode -> roleCode != null)
				.map(roleCode -> new SimpleGrantedAuthority("ROLE_" + roleCode))
				.toList();

		return User.withUsername(user.username())
				.password(user.passwordHash())
				.authorities(authorities)
				.disabled(!user.enabled())
				.accountLocked(user.accountLocked())
				.build();
	}

	private record UserRow(
			String username,
			String passwordHash,
			boolean enabled,
			boolean accountLocked,
			String roleCode) {
	}
}

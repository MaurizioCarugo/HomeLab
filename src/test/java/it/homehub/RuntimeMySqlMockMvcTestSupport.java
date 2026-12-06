package it.homehub;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.containers.MySQLContainer;

import it.homehub.core.users.PasswordChangeService;
import it.homehub.core.users.UserCreationRequest;
import it.homehub.core.users.UserManagementService;
import it.homehub.core.users.UserRole;

abstract class RuntimeMySqlMockMvcTestSupport {

	private static final String PASSWORD = "Runtime-test-password-2026";

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	protected JdbcTemplate jdbcTemplate;

	@Autowired
	private UserManagementService userManagementService;

	@Autowired
	private PasswordChangeService passwordChangeService;

	protected static void configureMySql(
			MySQLContainer<?> mysql,
			DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", mysql::getJdbcUrl);
		registry.add("spring.datasource.username", mysql::getUsername);
		registry.add("spring.datasource.password", mysql::getPassword);
		registry.add("spring.flyway.enabled", () -> true);
		registry.add("spring.flyway.user", mysql::getUsername);
		registry.add("spring.flyway.password", mysql::getPassword);
		registry.add("spring.sql.init.mode", () -> "never");
		registry.add("homehub.bootstrap-admin.username", () -> "runtime-bootstrap-admin");
		registry.add("homehub.bootstrap-admin.password", () -> "Runtime-bootstrap-password-2026");
	}

	protected TestAccount createAccount(UserRole role, String prefix) {
		String username = prefix + "-" + UUID.randomUUID().toString().replace("-", "");
		UserCreationRequest request = new UserCreationRequest();
		request.setUsername(username);
		request.setDisplayName("Runtime " + prefix);
		request.setRole(role);
		String temporaryPassword = userManagementService.createUser(request);
		passwordChangeService.changePassword(username, temporaryPassword, PASSWORD);
		return new TestAccount(username, PASSWORD);
	}

	protected void assertInvalidPasswordIsRejected(String username) throws Exception {
		mockMvc.perform(formLogin().user(username).password("invalid-runtime-password"))
				.andExpect(unauthenticated());
	}

	protected MockHttpSession login(TestAccount account) throws Exception {
		MvcResult result = mockMvc.perform(formLogin()
				.user(account.username())
				.password(account.password()))
				.andExpect(authenticated().withUsername(account.username()))
				.andReturn();
		return (MockHttpSession) result.getRequest().getSession(false);
	}

	protected record TestAccount(String username, String password) {
	}
}

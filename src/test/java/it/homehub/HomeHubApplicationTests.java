package it.homehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HomeHubApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void contextLoads() {
	}

	@Test
	void loginPageIsAvailableWithoutAuthentication() throws Exception {
		mockMvc.perform(get("/login"))
				.andExpect(status().isOk());
	}

	@Test
	void anonymousUsersAreRedirectedToLogin() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login"));
	}

	@Test
	void bootstrapAdminCanLogInAndReachProtectedHome() throws Exception {
		String passwordHash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM users WHERE username = ?",
				String.class,
				"test-admin");
		org.junit.jupiter.api.Assertions.assertNotEquals("test-admin-password", passwordHash);

		MvcResult loginResult = mockMvc.perform(formLogin().user("test-admin").password("test-admin-password"))
				.andExpect(authenticated().withUsername("test-admin"))
				.andReturn();

		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		mockMvc.perform(get("/").session(session))
				.andExpect(status().isOk());
	}

	@Test
	void invalidPasswordDoesNotAuthenticate() throws Exception {
		mockMvc.perform(formLogin().user("test-admin").password("wrong-password"))
				.andExpect(unauthenticated());
	}

	@Test
	void adminRouteRejectsNonAdminUsers() throws Exception {
		mockMvc.perform(get("/admin").with(user("member").roles("MEMBER")))
				.andExpect(status().isForbidden());
	}

	@Test
	void memberCannotAccessUserManagement() throws Exception {
		mockMvc.perform(get("/admin/users").with(user("member").roles("MEMBER")))
				.andExpect(status().isForbidden());
	}

	@Test
	void adminCanCreateMemberWithHashedPasswordAndViewAccount() throws Exception {
		mockMvc.perform(post("/admin/users")
				.with(user("test-admin").roles("ADMIN"))
				.with(csrf())
				.param("username", "new-member")
				.param("displayName", "Nuovo membro")
				.param("email", "new-member@example.test")
				.param("password", "initial-member-password")
				.param("role", "MEMBER"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/admin/users"));

		String passwordHash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM users WHERE username = ?",
				String.class,
				"new-member");
		org.junit.jupiter.api.Assertions.assertNotEquals("initial-member-password", passwordHash);
		org.junit.jupiter.api.Assertions.assertTrue(passwordEncoder.matches("initial-member-password", passwordHash));
		assertEquals("MEMBER", jdbcTemplate.queryForObject("""
				SELECT r.code
				FROM roles r
				JOIN user_roles ur ON ur.role_id = r.id
				JOIN users u ON u.id = ur.user_id
				WHERE u.username = ?
				""", String.class, "new-member"));

		mockMvc.perform(get("/admin/users").with(user("test-admin").roles("ADMIN")))
				.andExpect(status().isOk())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
						.string(org.hamcrest.Matchers.containsString("Nuovo membro")))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
						.string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(passwordHash))));
	}

	@Test
	void adminCanCreateGuest() throws Exception {
		mockMvc.perform(post("/admin/users")
				.with(user("test-admin").roles("ADMIN"))
				.with(csrf())
				.param("username", "new-guest")
				.param("displayName", "Ospite")
				.param("password", "initial-guest-password")
				.param("role", "GUEST"))
				.andExpect(status().is3xxRedirection());

		assertEquals("GUEST", jdbcTemplate.queryForObject("""
				SELECT r.code
				FROM roles r
				JOIN user_roles ur ON ur.role_id = r.id
				JOIN users u ON u.id = ur.user_id
				WHERE u.username = ?
				""", String.class, "new-guest"));
	}

	@Test
	void duplicateUsernameIsRejectedWithoutRepopulatingPassword() throws Exception {
		String submittedPassword = "must-not-be-rendered";
		String response = mockMvc.perform(post("/admin/users")
				.with(user("test-admin").roles("ADMIN"))
				.with(csrf())
				.param("username", "test-admin")
				.param("displayName", "Duplicato")
				.param("password", submittedPassword)
				.param("role", "MEMBER"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertTrue(response.contains("nome utente è già in uso"));
		assertFalse(response.contains(submittedPassword));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM users WHERE username = ?",
				Integer.class,
				"test-admin"));
	}

	@Test
	void logoutRequiresPostAndEndsTheSession() throws Exception {
		mockMvc.perform(logout())
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/login?logout"));
	}
}

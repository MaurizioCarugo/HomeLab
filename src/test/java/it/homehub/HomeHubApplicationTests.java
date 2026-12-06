package it.homehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import it.homehub.core.security.SecurityAuthorities;
import it.homehub.core.users.PasswordChangeService;
import it.homehub.core.users.UserAccountException;
import it.homehub.core.users.UserCreationRequest;
import it.homehub.core.users.UserManagementService;
import it.homehub.core.users.UserRole;
import it.homehub.core.users.UserUpdateRequest;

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

	@Autowired
	private UserDetailsService userDetailsService;

	@Autowired
	private UserManagementService userManagementService;

	@Autowired
	private PasswordChangeService passwordChangeService;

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
	void bootstrapAdminMustChangeTemporaryPasswordBeforeUsingHome() throws Exception {
		try {
			MvcResult initialLogin = mockMvc.perform(formLogin().user("test-admin").password("test-admin-password"))
					.andExpect(authenticated().withUsername("test-admin"))
					.andReturn();
			MockHttpSession initialSession = (MockHttpSession) initialLogin.getRequest().getSession(false);
			mockMvc.perform(get("/").session(initialSession))
					.andExpect(redirectedUrl("/account/password"));

			mockMvc.perform(post("/account/password")
					.session(initialSession)
					.with(csrf())
					.param("currentPassword", "test-admin-password")
					.param("newPassword", "new-bootstrap-password")
					.param("confirmPassword", "new-bootstrap-password"))
					.andExpect(redirectedUrl("/login?passwordChanged"));

			MvcResult changedLogin = mockMvc.perform(formLogin().user("test-admin").password("new-bootstrap-password"))
					.andExpect(authenticated().withUsername("test-admin"))
					.andReturn();
			MockHttpSession session = (MockHttpSession) changedLogin.getRequest().getSession(false);
			mockMvc.perform(get("/").session(session))
					.andExpect(status().isOk());
			assertFalse(hasAuthority(userDetailsService.loadUserByUsername("test-admin"),
					SecurityAuthorities.PASSWORD_CHANGE_REQUIRED));
		}
		finally {
			jdbcTemplate.update(
					"UPDATE users SET password_hash = ?, must_change_password = TRUE WHERE username = ?",
					passwordEncoder.encode("test-admin-password"),
					"test-admin");
		}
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
		MvcResult creationResult = mockMvc.perform(post("/admin/users")
				.with(adminUser())
				.with(csrf())
				.param("username", "new-member")
				.param("displayName", "Nuovo membro")
				.param("email", "new-member@example.test")
				.param("role", "MEMBER"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/admin/users"))
				.andReturn();
		String temporaryPassword = (String) creationResult.getFlashMap().get("temporaryPassword");
		assertNotNull(temporaryPassword);
		assertEquals(32, temporaryPassword.length());

		String passwordHash = jdbcTemplate.queryForObject(
				"SELECT password_hash FROM users WHERE username = ?",
				String.class,
				"new-member");
		assertTrue(passwordEncoder.matches(temporaryPassword, passwordHash));
		assertTrue(jdbcTemplate.queryForObject(
				"SELECT must_change_password FROM users WHERE username = ?",
				Boolean.class,
				"new-member"));
		assertEquals("MEMBER", jdbcTemplate.queryForObject("""
				SELECT r.code
				FROM roles r
				JOIN user_roles ur ON ur.role_id = r.id
				JOIN users u ON u.id = ur.user_id
				WHERE u.username = ?
				""", String.class, "new-member"));

		mockMvc.perform(get("/admin/users").with(adminUser()))
				.andExpect(status().isOk())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
						.string(org.hamcrest.Matchers.containsString("Nuovo membro")))
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
						.string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(passwordHash))));

		MvcResult temporaryLogin = mockMvc.perform(formLogin()
				.user("new-member")
				.password(temporaryPassword))
				.andExpect(authenticated().withUsername("new-member"))
				.andReturn();
		MockHttpSession temporarySession = (MockHttpSession) temporaryLogin.getRequest().getSession(false);
		mockMvc.perform(get("/").session(temporarySession))
				.andExpect(redirectedUrl("/account/password"));
		mockMvc.perform(post("/account/password")
				.session(temporarySession)
				.with(csrf())
				.param("currentPassword", temporaryPassword)
				.param("newPassword", "member-final-password")
				.param("confirmPassword", "member-final-password"))
				.andExpect(redirectedUrl("/login?passwordChanged"));
		MvcResult finalLogin = mockMvc.perform(formLogin()
				.user("new-member")
				.password("member-final-password"))
				.andExpect(authenticated().withUsername("new-member"))
				.andReturn();
		MockHttpSession finalSession = (MockHttpSession) finalLogin.getRequest().getSession(false);
		mockMvc.perform(get("/").session(finalSession))
				.andExpect(status().isOk());
	}

	@Test
	void adminCanCreateGuest() throws Exception {
		mockMvc.perform(post("/admin/users")
				.with(adminUser())
				.with(csrf())
				.param("username", "new-guest")
				.param("displayName", "Ospite")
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
	void duplicateUsernameIsRejected() throws Exception {
		String response = mockMvc.perform(post("/admin/users")
				.with(adminUser())
				.with(csrf())
				.param("username", "test-admin")
				.param("displayName", "Duplicato")
				.param("role", "MEMBER"))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();

		assertTrue(response.contains("nome utente è già in uso"));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM users WHERE username = ?",
				Integer.class,
				"test-admin"));
	}

	@Test
	void rolePermissionsControlFamilyTasksAccess() throws Exception {
		UserCreationRequest guestRequest = accountRequest("permission-guest", UserRole.GUEST);
		String guestTemporaryPassword = userManagementService.createUser(guestRequest);
		passwordChangeService.changePassword("permission-guest", guestTemporaryPassword, "guest-final-password");
		UserDetails guest = userDetailsService.loadUserByUsername("permission-guest");

		assertTrue(hasAuthority(guest, SecurityAuthorities.BOARD_READ));
		assertFalse(hasAuthority(guest, SecurityAuthorities.BOARD_WRITE));
		mockMvc.perform(get("/family/tasks").with(user(guest)))
				.andExpect(status().isNotFound());
		mockMvc.perform(post("/family/tasks").with(user(guest)).with(csrf()))
				.andExpect(status().isForbidden());

		UserCreationRequest memberRequest = accountRequest("permission-member", UserRole.MEMBER);
		String memberTemporaryPassword = userManagementService.createUser(memberRequest);
		passwordChangeService.changePassword("permission-member", memberTemporaryPassword, "member-final-password");
		UserDetails member = userDetailsService.loadUserByUsername("permission-member");
		assertTrue(hasAuthority(member, SecurityAuthorities.BOARD_READ));
		assertTrue(hasAuthority(member, SecurityAuthorities.BOARD_WRITE));
		mockMvc.perform(post("/family/tasks").with(user(member)).with(csrf()))
				.andExpect(status().isNotFound());

		UserDetails admin = userDetailsService.loadUserByUsername("test-admin");
		assertTrue(hasAuthority(admin, SecurityAuthorities.USER_MANAGE));
		assertTrue(hasAuthority(admin, SecurityAuthorities.BOARD_WRITE));
	}

	@Test
	void adminCanChangeMemberRoleAndDisableAccount() throws Exception {
		String username = "account-lifecycle-member";
		String temporaryPassword = userManagementService.createUser(accountRequest(username, UserRole.MEMBER));
		passwordChangeService.changePassword(username, temporaryPassword, "valid-member-password");
		Long id = jdbcTemplate.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				Long.class,
				username);
		mockMvc.perform(post("/admin/users/{id}", id)
				.with(adminUser())
				.with(csrf())
				.param("displayName", "Account aggiornato")
				.param("email", "account-updated@example.test")
				.param("role", "GUEST")
				.param("_enabled", "on"))
				.andExpect(status().is3xxRedirection());

		assertEquals("GUEST", jdbcTemplate.queryForObject("""
				SELECT r.code FROM roles r
				JOIN user_roles ur ON ur.role_id = r.id
				WHERE ur.user_id = ?
				""", String.class, id));
		assertFalse(jdbcTemplate.queryForObject(
				"SELECT enabled FROM users WHERE id = ?",
				Boolean.class,
				id));
		assertFalse(jdbcTemplate.queryForObject(
				"SELECT must_change_password FROM users WHERE id = ?",
				Boolean.class,
				id));
		mockMvc.perform(formLogin().user(username).password("valid-member-password"))
				.andExpect(unauthenticated());
		mockMvc.perform(get("/admin/users/{id}/edit", id).with(adminUser()))
				.andExpect(status().isOk());
	}

	@Test
	void adminPasswordResetIsOneTimeAndExpiresExistingSessions() throws Exception {
		String username = "resettable-member";
		String initialPassword = userManagementService.createUser(accountRequest(username, UserRole.MEMBER));
		passwordChangeService.changePassword(username, initialPassword, "member-old-password");
		Long id = jdbcTemplate.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				Long.class,
				username);
		MvcResult login = mockMvc.perform(formLogin().user(username).password("member-old-password"))
				.andExpect(authenticated().withUsername(username))
				.andReturn();
		MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);

		MvcResult reset = mockMvc.perform(post("/admin/users/{id}/reset-password", id)
				.with(adminUser())
				.with(csrf()))
				.andExpect(status().is3xxRedirection())
				.andReturn();
		String temporaryPassword = (String) reset.getFlashMap().get("temporaryPassword");
		assertNotNull(temporaryPassword);
		assertTrue(passwordEncoder.matches(
				temporaryPassword,
				jdbcTemplate.queryForObject(
						"SELECT password_hash FROM users WHERE id = ?",
						String.class,
						id)));
		assertTrue(jdbcTemplate.queryForObject(
				"SELECT must_change_password FROM users WHERE id = ?",
				Boolean.class,
				id));
		MockHttpSession adminSession = (MockHttpSession) reset.getRequest().getSession(false);
		mockMvc.perform(get("/admin/users/{id}/edit", id).session(adminSession))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(temporaryPassword)));
		mockMvc.perform(get("/admin/users/{id}/edit", id).session(adminSession))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.not(
						org.hamcrest.Matchers.containsString(temporaryPassword))));
		mockMvc.perform(get("/").session(session))
				.andExpect(redirectedUrl("/login?expired"));

		MvcResult resetLogin = mockMvc.perform(formLogin().user(username).password(temporaryPassword))
				.andExpect(authenticated().withUsername(username))
				.andReturn();
		MockHttpSession resetSession = (MockHttpSession) resetLogin.getRequest().getSession(false);
		mockMvc.perform(get("/").session(resetSession))
				.andExpect(redirectedUrl("/account/password"));
	}

	@Test
	void adminCannotDisableSelfOrTheLastEnabledAdministrator() {
		Long adminId = jdbcTemplate.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				Long.class,
				"test-admin");
		UserUpdateRequest disable = new UserUpdateRequest();
		disable.setDisplayName("Admin");
		disable.setEnabled(false);

		assertTrue(org.junit.jupiter.api.Assertions.assertThrows(
				UserAccountException.class,
				() -> userManagementService.updateUser(adminId, disable, "test-admin"))
				.getMessage().contains("Non puoi disattivare il tuo account"));
		assertTrue(org.junit.jupiter.api.Assertions.assertThrows(
				UserAccountException.class,
				() -> userManagementService.updateUser(adminId, disable, "another-admin"))
				.getMessage().contains("ultimo amministratore"));
	}

	@Test
	void logoutRequiresPostAndEndsTheSession() throws Exception {
		mockMvc.perform(logout())
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/login?logout"));
	}

	private static RequestPostProcessor adminUser() {
		return user("test-admin").authorities(
				new SimpleGrantedAuthority("ROLE_ADMIN"),
				new SimpleGrantedAuthority(SecurityAuthorities.USER_MANAGE),
				new SimpleGrantedAuthority(SecurityAuthorities.BOARD_READ),
				new SimpleGrantedAuthority(SecurityAuthorities.BOARD_WRITE));
	}

	private static UserCreationRequest accountRequest(String username, UserRole role) {
		UserCreationRequest request = new UserCreationRequest();
		request.setUsername(username);
		request.setDisplayName(username);
		request.setRole(role);
		return request;
	}

	private static boolean hasAuthority(UserDetails user, String authority) {
		return user.getAuthorities().stream()
				.anyMatch(grantedAuthority -> authority.equals(grantedAuthority.getAuthority()));
	}
}

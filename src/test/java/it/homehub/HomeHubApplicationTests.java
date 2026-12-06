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

import java.time.LocalDate;
import java.util.List;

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
import it.homehub.modules.family.tasks.FamilyTaskForm;
import it.homehub.modules.family.tasks.FamilyTaskService;
import it.homehub.modules.family.tasks.TaskFrequency;
import it.homehub.modules.family.tasks.TaskOperationException;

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

	@Autowired
	private FamilyTaskService familyTaskService;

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
				.andExpect(status().isOk());
		mockMvc.perform(get("/family/tasks/new").with(user(guest)))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/family/tasks").with(user(guest)).with(csrf()))
				.andExpect(status().isForbidden());

		UserCreationRequest memberRequest = accountRequest("permission-member", UserRole.MEMBER);
		String memberTemporaryPassword = userManagementService.createUser(memberRequest);
		passwordChangeService.changePassword("permission-member", memberTemporaryPassword, "member-final-password");
		UserDetails member = userDetailsService.loadUserByUsername("permission-member");
		assertTrue(hasAuthority(member, SecurityAuthorities.BOARD_READ));
		assertTrue(hasAuthority(member, SecurityAuthorities.BOARD_WRITE));
		mockMvc.perform(post("/family/tasks").with(user(member)).with(csrf()))
				.andExpect(status().isOk());
		mockMvc.perform(get("/family/tasks/new").with(user(member)))
				.andExpect(status().isOk());
		mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
				.delete("/family/tasks")
				.with(user(member))
				.with(csrf()))
				.andExpect(status().isForbidden());

		UserDetails admin = userDetailsService.loadUserByUsername("test-admin");
		assertTrue(hasAuthority(admin, SecurityAuthorities.USER_MANAGE));
		assertTrue(hasAuthority(admin, SecurityAuthorities.BOARD_WRITE));
	}

	@Test
	void memberCanManageSharedTasksAndGuestCanOnlyRead() throws Exception {
		Long assigneeId = createMemberAccount("task-ui-member");
		assertTrue(familyTaskService.findAssignees().stream()
				.anyMatch(assignee -> "test-admin".equals(assignee.username())));
		UserDetails member = userDetailsService.loadUserByUsername("task-ui-member");
		mockMvc.perform(get("/family/tasks/new").with(user(member)))
				.andExpect(status().isOk());

		mockMvc.perform(post("/family/tasks")
				.with(user(member))
				.with(csrf())
				.param("title", "Pulire il filtro")
				.param("description", "Filtro della cucina")
				.param("dueDate", "2027-01-31")
				.param("assignedUserId", assigneeId.toString())
				.param("recurrenceFrequency", "MONTHLY"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/family/tasks"));

		Long occurrenceId = jdbcTemplate.queryForObject(
				"SELECT id FROM family_task_occurrences WHERE title = ?",
				Long.class,
				"Pulire il filtro");
		mockMvc.perform(get("/family/tasks").with(user(member)))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Pulire il filtro")));
		mockMvc.perform(get("/family/tasks/{id}/edit", occurrenceId).with(user(member)))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Ogni mese")));
		mockMvc.perform(post("/family/tasks/{id}/complete", occurrenceId)
				.with(user(member))
				.with(csrf()))
				.andExpect(status().is3xxRedirection());

		createGuestAccount("task-ui-guest");
		UserDetails guest = userDetailsService.loadUserByUsername("task-ui-guest");
		assertFalse(familyTaskService.findAssignees().stream()
				.anyMatch(assignee -> "task-ui-guest".equals(assignee.username())));
		mockMvc.perform(get("/family/tasks").with(user(guest)))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Pulire il filtro")));
		mockMvc.perform(post("/family/tasks/{id}/complete", occurrenceId)
				.with(user(guest))
				.with(csrf()))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/family/tasks/{id}/edit", occurrenceId).with(user(guest)))
				.andExpect(status().isForbidden());
	}

	@Test
	void monthlyRecurringTaskKeepsHistoryAndAnchorsToOriginalDay() {
		Long assigneeId = createMemberAccount("monthly-task-member");
		FamilyTaskForm form = taskForm(
				"Controllare filtro",
				LocalDate.of(2027, 1, 31),
				TaskFrequency.MONTHLY,
				assigneeId);
		Long firstOccurrenceId = familyTaskService.create(form);

		familyTaskService.complete(firstOccurrenceId);
		Long seriesId = jdbcTemplate.queryForObject(
				"SELECT series_id FROM family_task_occurrences WHERE id = ?",
				Long.class,
				firstOccurrenceId);
		List<LocalDate> dueDates = jdbcTemplate.query(
				"SELECT due_date FROM family_task_occurrences WHERE series_id = ? ORDER BY sequence_number",
				(resultSet, rowNumber) -> resultSet.getDate("due_date").toLocalDate(),
				seriesId);
		assertEquals(List.of(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28)), dueDates);
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_task_occurrences WHERE series_id = ? AND status = 'COMPLETED'",
				Integer.class,
				seriesId));

		assertTrue(org.junit.jupiter.api.Assertions.assertThrows(
				TaskOperationException.class,
				() -> familyTaskService.complete(firstOccurrenceId))
				.getMessage().contains("già stata completata"));
		assertTrue(org.junit.jupiter.api.Assertions.assertThrows(
				TaskOperationException.class,
				() -> familyTaskService.update(firstOccurrenceId, form))
				.getMessage().contains("non possono essere modificate"));
		assertEquals(2, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_task_occurrences WHERE series_id = ?",
				Integer.class,
				seriesId));

		Long secondOccurrenceId = jdbcTemplate.queryForObject(
				"SELECT id FROM family_task_occurrences WHERE series_id = ? AND sequence_number = 2",
				Long.class,
				seriesId);
		FamilyTaskForm secondForm = familyTaskService.findForm(secondOccurrenceId);
		familyTaskService.update(secondOccurrenceId, secondForm);
		familyTaskService.complete(secondOccurrenceId);
		assertEquals(LocalDate.of(2027, 3, 31), jdbcTemplate.queryForObject(
				"SELECT due_date FROM family_task_occurrences WHERE series_id = ? AND sequence_number = 3",
				LocalDate.class,
				seriesId));
	}

	@Test
	void oneOffTaskCanBeCreatedWithoutDueDateAndDoesNotCreateAnotherOccurrence() {
		Long occurrenceId = familyTaskService.create(taskForm("Riordinare ingresso", null, null, null));
		familyTaskService.complete(occurrenceId);

		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_task_occurrences WHERE id = ?",
				Integer.class,
				occurrenceId));
		assertEquals("COMPLETED", jdbcTemplate.queryForObject(
				"SELECT status FROM family_task_occurrences WHERE id = ?",
				String.class,
				occurrenceId));
		assertNotNull(jdbcTemplate.queryForObject(
				"SELECT completed_at FROM family_task_occurrences WHERE id = ?",
				java.sql.Timestamp.class,
				occurrenceId));
	}

	@Test
	void stoppingRecurrenceAndRejectingGuestAssigneesWorks() {
		Long guestId = createGuestAccount("task-guest");
		FamilyTaskForm form = taskForm(
				"Attività ricorrente",
				LocalDate.of(2027, 2, 1),
				TaskFrequency.WEEKLY,
				null);
		Long firstOccurrenceId = familyTaskService.create(form);
		familyTaskService.complete(firstOccurrenceId);
		Long seriesId = jdbcTemplate.queryForObject(
				"SELECT series_id FROM family_task_occurrences WHERE id = ?",
				Long.class,
				firstOccurrenceId);
		Long secondOccurrenceId = jdbcTemplate.queryForObject(
				"SELECT id FROM family_task_occurrences WHERE sequence_number = 2 AND series_id = ?",
				Long.class,
				seriesId);
		assertEquals(LocalDate.of(2027, 2, 8), jdbcTemplate.queryForObject(
				"SELECT due_date FROM family_task_occurrences WHERE id = ?",
				LocalDate.class,
				secondOccurrenceId));

		FamilyTaskForm nextForm = familyTaskService.findForm(secondOccurrenceId);
		nextForm.setRecurrenceFrequency(null);
		familyTaskService.update(secondOccurrenceId, nextForm);
		familyTaskService.complete(secondOccurrenceId);
		assertEquals(2, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_task_occurrences WHERE series_id = ?",
				Integer.class,
				seriesId));

		Long dailyOccurrenceId = familyTaskService.create(taskForm(
				"Annaffiare piante",
				LocalDate.of(2027, 2, 1),
				TaskFrequency.DAILY,
				null));
		familyTaskService.complete(dailyOccurrenceId);
		Long dailySeriesId = jdbcTemplate.queryForObject(
				"SELECT series_id FROM family_task_occurrences WHERE id = ?",
				Long.class,
				dailyOccurrenceId);
		assertEquals(LocalDate.of(2027, 2, 2), jdbcTemplate.queryForObject(
				"SELECT due_date FROM family_task_occurrences WHERE sequence_number = 2 AND series_id = ?",
				LocalDate.class,
				dailySeriesId));

		FamilyTaskForm invalidAssignee = taskForm("Assegnazione non valida", null, null, guestId);
		assertTrue(org.junit.jupiter.api.Assertions.assertThrows(
				TaskOperationException.class,
				() -> familyTaskService.create(invalidAssignee))
				.getMessage().contains("MEMBER o ADMIN"));

		Long disabledMemberId = createMemberAccount("disabled-task-assignee");
		jdbcTemplate.update("UPDATE users SET enabled = FALSE WHERE id = ?", disabledMemberId);
		FamilyTaskForm inactiveAssignee = taskForm("Assegnazione a account disattivato", null, null, disabledMemberId);
		assertTrue(org.junit.jupiter.api.Assertions.assertThrows(
				TaskOperationException.class,
				() -> familyTaskService.create(inactiveAssignee))
				.getMessage().contains("account attivo"));

		FamilyTaskForm missingRecurrenceDate = taskForm(
				"Ricorrenza senza data",
				null,
				TaskFrequency.DAILY,
				null);
		TaskOperationException dateException = org.junit.jupiter.api.Assertions.assertThrows(
				TaskOperationException.class,
				() -> familyTaskService.create(missingRecurrenceDate));
		assertEquals("dueDate", dateException.getField());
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

	private Long createMemberAccount(String username) {
		String temporaryPassword = userManagementService.createUser(accountRequest(username, UserRole.MEMBER));
		passwordChangeService.changePassword(username, temporaryPassword, "valid-member-password");
		return jdbcTemplate.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				Long.class,
				username);
	}

	private Long createGuestAccount(String username) {
		String temporaryPassword = userManagementService.createUser(accountRequest(username, UserRole.GUEST));
		passwordChangeService.changePassword(username, temporaryPassword, "valid-guest-password");
		return jdbcTemplate.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				Long.class,
				username);
	}

	private static FamilyTaskForm taskForm(
			String title,
			LocalDate dueDate,
			TaskFrequency frequency,
			Long assignedUserId) {
		FamilyTaskForm form = new FamilyTaskForm();
		form.setTitle(title);
		form.setDueDate(dueDate);
		form.setRecurrenceFrequency(frequency);
		form.setAssignedUserId(assignedUserId);
		return form;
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

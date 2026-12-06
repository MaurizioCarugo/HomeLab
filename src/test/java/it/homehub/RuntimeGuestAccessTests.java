package it.homehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import it.homehub.core.users.UserRole;
import it.homehub.modules.family.tasks.FamilyTaskForm;
import it.homehub.modules.family.tasks.FamilyTaskService;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RuntimeGuestAccessTests extends RuntimeMySqlMockMvcTestSupport {

	@Container
	private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
			.withDatabaseName("homehub")
			.withUsername("homehub_runtime")
			.withPassword("runtime-test-password");

	@DynamicPropertySource
	static void mysqlProperties(DynamicPropertyRegistry registry) {
		configureMySql(MYSQL, registry);
	}

	@Autowired
	private FamilyTaskService familyTaskService;

	@Test
	void guestCanReadPersistedTaskButCannotCompleteIt() throws Exception {
		TestAccount guest = createAccount(UserRole.GUEST, "runtime-guest");
		assertInvalidPasswordIsRejected(guest.username());
		String title = "runtime-guest-visible-" + UUID.randomUUID();
		FamilyTaskForm form = new FamilyTaskForm();
		form.setTitle(title);
		form.setDueDate(LocalDate.now().plusDays(1));
		Long occurrenceId = familyTaskService.create(form);
		MockHttpSession session = login(guest);

		String page = mockMvc.perform(get("/family/tasks").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(title)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertFalse(page.contains("Nuova attività"));
		assertFalse(page.contains("Modifica"));
		assertFalse(page.contains("Completa"));
		assertTrue(jdbcTemplate.queryForObject(
				"SELECT status = 'OPEN' FROM family_task_occurrences WHERE id = ?",
				Boolean.class,
				occurrenceId));

		mockMvc.perform(post("/family/tasks/{id}/complete", occurrenceId)
				.session(session)
				.with(csrf()))
				.andExpect(status().isForbidden());
		assertEquals("OPEN", jdbcTemplate.queryForObject(
				"SELECT status FROM family_task_occurrences WHERE id = ?",
				String.class,
				occurrenceId));
	}
}

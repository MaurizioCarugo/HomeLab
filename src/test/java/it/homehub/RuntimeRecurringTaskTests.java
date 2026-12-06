package it.homehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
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

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RuntimeRecurringTaskTests extends RuntimeMySqlMockMvcTestSupport {

	@Container
	private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
			.withDatabaseName("homehub")
			.withUsername("homehub_runtime")
			.withPassword("runtime-test-password");

	@DynamicPropertySource
	static void mysqlProperties(DynamicPropertyRegistry registry) {
		configureMySql(MYSQL, registry);
	}

	@Test
	void memberCompletesMonthlyTaskAndReadsNextOccurrenceAndHistory() throws Exception {
		TestAccount member = createAccount(UserRole.MEMBER, "runtime-recurring-member");
		assertInvalidPasswordIsRejected(member.username());
		MockHttpSession session = login(member);
		String title = "runtime-monthly-" + UUID.randomUUID();

		mockMvc.perform(post("/family/tasks")
				.session(session)
				.with(csrf())
				.param("title", title)
				.param("dueDate", "2027-01-31")
				.param("recurrenceFrequency", "MONTHLY"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/family/tasks"));

		Long firstOccurrenceId = jdbcTemplate.queryForObject(
				"SELECT id FROM family_task_occurrences WHERE title = ? AND sequence_number = 1",
				Long.class,
				title);
		mockMvc.perform(post("/family/tasks/{id}/complete", firstOccurrenceId)
				.session(session)
				.with(csrf()))
				.andExpect(status().is3xxRedirection());

		mockMvc.perform(get("/family/tasks").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(title)));
		Long seriesId = jdbcTemplate.queryForObject(
				"SELECT series_id FROM family_task_occurrences WHERE id = ?",
				Long.class,
				firstOccurrenceId);
		assertEquals(2, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_task_occurrences WHERE series_id = ?",
				Integer.class,
				seriesId));
		assertEquals("COMPLETED", jdbcTemplate.queryForObject(
				"SELECT status FROM family_task_occurrences WHERE id = ?",
				String.class,
				firstOccurrenceId));
		assertEquals(LocalDate.of(2027, 2, 28), jdbcTemplate.queryForObject(
				"SELECT due_date FROM family_task_occurrences WHERE series_id = ? AND sequence_number = 2",
				LocalDate.class,
				seriesId));
	}
}

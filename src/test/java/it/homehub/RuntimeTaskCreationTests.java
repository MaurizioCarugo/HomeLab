package it.homehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
class RuntimeTaskCreationTests extends RuntimeMySqlMockMvcTestSupport {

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
	void memberLoginCreatesAndReadsBackTaskAfterInvalidLoginIsRejected() throws Exception {
		TestAccount member = createAccount(UserRole.MEMBER, "runtime-member");
		assertInvalidPasswordIsRejected(member.username());
		MockHttpSession session = login(member);
		String title = "runtime-task-" + UUID.randomUUID();
		Long memberId = jdbcTemplate.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				Long.class,
				member.username());

		mockMvc.perform(get("/family/tasks/new").session(session))
				.andExpect(status().isOk());
		mockMvc.perform(post("/family/tasks")
				.session(session)
				.with(csrf())
				.param("title", title)
				.param("description", "Persisted by the runtime integration test")
				.param("dueDate", LocalDate.now().plusDays(2).toString())
				.param("assignedUserId", memberId.toString()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/family/tasks"));

		mockMvc.perform(get("/family/tasks").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(title)));
		mockMvc.perform(get("/").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(title)));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_task_occurrences WHERE title = ? AND status = 'OPEN'",
				Integer.class,
				title));
		assertTrue(jdbcTemplate.queryForObject(
				"SELECT assigned_user_id = ? FROM family_task_occurrences WHERE title = ?",
				Boolean.class,
				memberId,
				title));
	}
}

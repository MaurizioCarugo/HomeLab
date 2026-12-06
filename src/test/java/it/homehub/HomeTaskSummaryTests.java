package it.homehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;

import it.homehub.core.users.PasswordChangeService;
import it.homehub.core.users.UserCreationRequest;
import it.homehub.core.users.UserManagementService;
import it.homehub.core.users.UserRole;
import it.homehub.modules.family.tasks.FamilyTaskForm;
import it.homehub.modules.family.tasks.FamilyTaskService;
import it.homehub.modules.family.tasks.FamilyTaskSummary;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HomeTaskSummaryTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private FamilyTaskService familyTaskService;

	@Autowired
	private UserManagementService userManagementService;

	@Autowired
	private PasswordChangeService passwordChangeService;

	@Autowired
	private UserDetailsService userDetailsService;

	@BeforeEach
	void clearTaskData() {
		jdbcTemplate.update("DELETE FROM family_task_occurrences");
		jdbcTemplate.update("DELETE FROM family_task_series");
	}

	@Test
	void guestSeesOpenCountAndFiveNearestDueTasksIncludingOverdue() throws Exception {
		LocalDate today = LocalDate.now(ZoneOffset.UTC);
		String prefix = "home-summary-" + UUID.randomUUID();
		List<String> orderedTitles = new ArrayList<>();
		for (int offset = -1; offset <= 4; offset++) {
			String title = prefix + "-due-" + offset;
			createTask(title, today.plusDays(offset));
			if (offset <= 3) {
				orderedTitles.add(title);
			}
		}
		String noDueDateTitle = prefix + "-no-date";
		createTask(noDueDateTitle, null);
		String outsideWindowTitle = prefix + "-outside";
		createTask(outsideWindowTitle, today.plusDays(8));
		Long completedId = createTask(prefix + "-completed", today.plusDays(1));
		familyTaskService.complete(completedId);

		UserDetails guest = createGuest(prefix + "-guest");
		MvcResult result = mockMvc.perform(get("/").with(user(guest)))
				.andExpect(status().isOk())
				.andReturn();
		String html = result.getResponse().getContentAsString();
		FamilyTaskSummary summary = (FamilyTaskSummary) result.getModelAndView()
				.getModel()
				.get("taskSummary");

		assertEquals(8, summary.openCount());
		assertEquals(5, summary.dueTasks().size());
		assertEquals(orderedTitles, summary.dueTasks().stream().map(task -> task.title()).toList());
		assertTrue(html.contains("Attività aperte:"));
		assertTrue(html.contains("Vedi tutte le attività"));
		assertFalse(html.contains(noDueDateTitle));
		assertFalse(html.contains(outsideWindowTitle));
		assertFalse(html.contains(prefix + "-completed"));
	}

	@Test
	void dueDateAtSevenDayBoundaryIsIncludedAndLaterDateIsExcluded() throws Exception {
		LocalDate today = LocalDate.now(ZoneOffset.UTC);
		String prefix = "home-summary-boundary-" + UUID.randomUUID();
		String boundaryTitle = prefix + "-day-seven";
		String laterTitle = prefix + "-day-eight";
		createTask(boundaryTitle, today.plusDays(7));
		createTask(laterTitle, today.plusDays(8));

		MvcResult result = mockMvc.perform(get("/").with(user("test-admin").roles("ADMIN")))
				.andExpect(status().isOk())
				.andReturn();
		String html = result.getResponse().getContentAsString();
		FamilyTaskSummary summary = (FamilyTaskSummary) result.getModelAndView()
				.getModel()
				.get("taskSummary");

		assertEquals(2, summary.openCount());
		assertEquals(List.of(boundaryTitle), summary.dueTasks().stream().map(task -> task.title()).toList());
		assertTrue(html.contains(boundaryTitle));
		assertFalse(html.contains(laterTitle));
	}

	private Long createTask(String title, LocalDate dueDate) {
		FamilyTaskForm form = new FamilyTaskForm();
		form.setTitle(title);
		form.setDueDate(dueDate);
		return familyTaskService.create(form);
	}

	private UserDetails createGuest(String username) {
		UserCreationRequest request = new UserCreationRequest();
		request.setUsername(username);
		request.setDisplayName("Home summary guest");
		request.setRole(UserRole.GUEST);
		String temporaryPassword = userManagementService.createUser(request);
		passwordChangeService.changePassword(username, temporaryPassword, "guest-summary-password");
		return userDetailsService.loadUserByUsername(username);
	}
}

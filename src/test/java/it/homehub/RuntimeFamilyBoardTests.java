package it.homehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import it.homehub.modules.family.board.FamilyNoteForm;
import it.homehub.modules.family.board.FamilyNoteService;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RuntimeFamilyBoardTests extends RuntimeMySqlMockMvcTestSupport {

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
	private FamilyNoteService familyNoteService;

	@Test
	void boardStylesheetIsServedAsAStaticResource() throws Exception {
		mockMvc.perform(get("/css/family-board.css"))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(".board-grid")));
	}

	@Test
	void memberCanCreateEditArchiveAndRestoreSharedNote() throws Exception {
		TestAccount member = createAccount(UserRole.MEMBER, "runtime-board-member");
		MockHttpSession session = login(member);
		String title = "runtime-note-" + UUID.randomUUID();

		mockMvc.perform(get("/family/board").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Family Board")));

		mockMvc.perform(post("/family/board/notes")
				.session(session)
				.with(csrf())
				.param("title", " ")
				.param("content", ""))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Inserisci il titolo.")));
		assertEquals(0, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_board_notes WHERE title = ' '",
				Integer.class));

		mockMvc.perform(post("/family/board/notes")
				.session(session)
				.with(csrf())
				.param("title", title)
				.param("content", "Promemoria condiviso")
				.param("highlighted", "true"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/family/board"));

		Long noteId = jdbcTemplate.queryForObject(
				"SELECT id FROM family_board_notes WHERE title = ?",
				Long.class,
				title);
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_board_notes WHERE title = ? AND highlighted = TRUE AND archived = FALSE",
				Integer.class,
				title));
		assertEquals(memberId(member.username()), jdbcTemplate.queryForObject(
				"SELECT created_by_id FROM family_board_notes WHERE id = ?",
				Long.class,
				noteId));

		mockMvc.perform(get("/family/board").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(title)))
				.andExpect(content().string(org.hamcrest.Matchers.containsString("In evidenza")));

		mockMvc.perform(post("/family/board/notes/{id}", noteId)
				.session(session)
				.with(csrf())
				.param("title", title + "-updated")
				.param("content", "Contenuto aggiornato")
				.param("highlighted", "false"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/family/board"));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_board_notes WHERE id = ? AND title = ? AND highlighted = FALSE",
				Integer.class,
				noteId,
				title + "-updated"));

		mockMvc.perform(post("/family/board/notes/{id}/archive", noteId)
				.session(session)
				.with(csrf()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/family/board"));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_board_notes WHERE id = ? AND archived = TRUE",
				Integer.class,
				noteId));
		mockMvc.perform(get("/family/board").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.not(
						org.hamcrest.Matchers.containsString(title + "-updated"))));
		mockMvc.perform(get("/family/board/notes/archived").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(title + "-updated")));

		mockMvc.perform(post("/family/board/notes/{id}/restore", noteId)
				.session(session)
				.with(csrf()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/family/board/notes/archived"));
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM family_board_notes WHERE id = ? AND archived = FALSE",
				Integer.class,
				noteId));
		mockMvc.perform(get("/family/board").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(title + "-updated")));
	}

	@Test
	void guestCanReadBoardButCannotWriteNotes() throws Exception {
		FamilyNoteForm form = new FamilyNoteForm();
		form.setTitle("runtime-shared-note-" + UUID.randomUUID());
		form.setContent("Read-only note");
		familyNoteService.create(form, "runtime-bootstrap-admin");

		TestAccount guest = createAccount(UserRole.GUEST, "runtime-board-guest");
		MockHttpSession session = login(guest);
		String page = mockMvc.perform(get("/family/board").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(form.getTitle())))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertFalse(page.contains("Nuova nota"));
		assertFalse(page.contains("Archivia"));

		mockMvc.perform(get("/family/board/notes/new").session(session))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/family/board/notes")
				.session(session)
				.with(csrf())
				.param("title", "guest-write-attempt"))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/family/board/notes/1/archive")
				.session(session)
				.with(csrf()))
				.andExpect(status().isForbidden());
		assertTrue(jdbcTemplate.queryForObject(
				"SELECT COUNT(*) = 0 FROM family_board_notes WHERE title = 'guest-write-attempt'",
				Boolean.class));
	}

	private Long memberId(String username) {
		return jdbcTemplate.queryForObject(
				"SELECT id FROM users WHERE username = ?",
				Long.class,
				username);
	}
}

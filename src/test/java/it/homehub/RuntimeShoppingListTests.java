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
import it.homehub.modules.family.shopping.ShoppingItemForm;
import it.homehub.modules.family.shopping.ShoppingListService;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RuntimeShoppingListTests extends RuntimeMySqlMockMvcTestSupport {

	@Container
	private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
			.withDatabaseName("homehub")
			.withUsername("homehub_shopping")
			.withPassword("shopping-test-password");

	@DynamicPropertySource
	static void mysqlProperties(DynamicPropertyRegistry registry) {
		configureMySql(MYSQL, registry);
	}

	@Autowired
	private ShoppingListService shoppingListService;

	@Test
	void memberCanAddRenameToggleAndRemoveItems() throws Exception {
		TestAccount member = createAccount(UserRole.MEMBER, "runtime-shopping-member");
		MockHttpSession session = login(member);
		String product = "runtime-shopping-" + UUID.randomUUID();

		mockMvc.perform(get("/family/shopping-list").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("La lista è vuota.")));

		mockMvc.perform(post("/family/shopping-list/items")
				.session(session)
				.with(csrf())
				.param("name", " "))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Inserisci il nome del prodotto.")));
		assertEquals(0, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM shopping_list_items",
				Integer.class));

		mockMvc.perform(post("/family/shopping-list/items")
				.session(session)
				.with(csrf())
				.param("name", product))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/family/shopping-list"));
		Long itemId = jdbcTemplate.queryForObject(
				"SELECT id FROM shopping_list_items WHERE name = ?",
				Long.class,
				product);
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM shopping_list_items WHERE id = ? AND purchased = FALSE",
				Integer.class,
				itemId));

		mockMvc.perform(post("/family/shopping-list/items/{id}", itemId)
				.session(session)
				.with(csrf())
				.param("name", product + "-updated"))
				.andExpect(status().is3xxRedirection());
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM shopping_list_items WHERE id = ? AND name = ?",
				Integer.class,
				itemId,
				product + "-updated"));

		mockMvc.perform(post("/family/shopping-list/items/{id}/toggle", itemId)
				.session(session)
				.with(csrf()))
				.andExpect(status().is3xxRedirection());
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM shopping_list_items WHERE id = ? AND purchased = TRUE",
				Integer.class,
				itemId));
		mockMvc.perform(get("/family/shopping-list").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Acquistati")))
				.andExpect(content().string(org.hamcrest.Matchers.containsString(product + "-updated")));

		mockMvc.perform(post("/family/shopping-list/items/{id}/toggle", itemId)
				.session(session)
				.with(csrf()))
				.andExpect(status().is3xxRedirection());
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM shopping_list_items WHERE id = ? AND purchased = FALSE",
				Integer.class,
				itemId));

		mockMvc.perform(post("/family/shopping-list/items/{id}/remove", itemId)
				.session(session)
				.with(csrf()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/family/shopping-list"));
		assertEquals(0, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM shopping_list_items WHERE id = ?",
				Integer.class,
				itemId));
		mockMvc.perform(get("/family/shopping-list").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString("La lista è vuota.")));
	}

	@Test
	void guestCanReadItemsButCannotEditOrWrite() throws Exception {
		String product = "runtime-shopping-guest-" + UUID.randomUUID();
		ShoppingItemForm form = new ShoppingItemForm();
		form.setName(product);
		Long itemId = shoppingListService.add(form);

		TestAccount guest = createAccount(UserRole.GUEST, "runtime-shopping-guest");
		MockHttpSession session = login(guest);
		String page = mockMvc.perform(get("/family/shopping-list").session(session))
				.andExpect(status().isOk())
				.andExpect(content().string(org.hamcrest.Matchers.containsString(product)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertTrue(page.contains("Accesso in sola lettura"));
		assertFalse(page.contains("Aggiungi un prodotto"));
		assertFalse(page.contains("Rimuovi"));

		mockMvc.perform(get("/family/shopping-list/items/{id}/edit", itemId).session(session))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/family/shopping-list/items")
				.session(session)
				.with(csrf())
				.param("name", "guest-write-attempt"))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/family/shopping-list/items/{id}/toggle", itemId)
				.session(session)
				.with(csrf()))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/family/shopping-list/items/{id}/remove", itemId)
				.session(session)
				.with(csrf()))
				.andExpect(status().isForbidden());
		assertEquals(1, jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM shopping_list_items WHERE id = ? AND name = ? AND purchased = FALSE",
				Integer.class,
				itemId,
				product));
	}
}

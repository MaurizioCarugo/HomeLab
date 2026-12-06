package it.maurizioc.HomeLab;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HomeLabApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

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
	void logoutRequiresPostAndEndsTheSession() throws Exception {
		mockMvc.perform(logout())
				.andExpect(unauthenticated())
				.andExpect(redirectedUrl("/login?logout"));
	}
}

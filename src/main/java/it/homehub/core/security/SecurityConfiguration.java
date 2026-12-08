package it.homehub.core.security;

import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfiguration {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers("/login", "/css/**", "/js/**", "/images/**", "/favicon.ico").permitAll()
						.requestMatchers("/account/password").authenticated()
						.requestMatchers("/admin/users", "/admin/users/**").hasAuthority(SecurityAuthorities.USER_MANAGE)
						.requestMatchers("/admin/**").hasRole("ADMIN")
						.requestMatchers(HttpMethod.GET, "/family/board/notes/new", "/family/board/notes/*/edit")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers(HttpMethod.HEAD, "/family/board/notes/new", "/family/board/notes/*/edit")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers(HttpMethod.GET, "/family/board", "/family/board/notes/archived")
								.hasAuthority(SecurityAuthorities.BOARD_READ)
						.requestMatchers(HttpMethod.HEAD, "/family/board", "/family/board/notes/archived")
								.hasAuthority(SecurityAuthorities.BOARD_READ)
						.requestMatchers(HttpMethod.POST, "/family/board/notes", "/family/board/notes/**")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers(HttpMethod.PUT, "/family/board/notes", "/family/board/notes/**")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers(HttpMethod.PATCH, "/family/board/notes", "/family/board/notes/**")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers("/family/board", "/family/board/**").denyAll()
						.requestMatchers(HttpMethod.GET, "/family/shopping-list/items/*/edit")
								.hasAuthority(SecurityAuthorities.SHOPPING_WRITE)
						.requestMatchers(HttpMethod.HEAD, "/family/shopping-list/items/*/edit")
								.hasAuthority(SecurityAuthorities.SHOPPING_WRITE)
						.requestMatchers(HttpMethod.GET, "/family/shopping-list")
								.hasAuthority(SecurityAuthorities.SHOPPING_READ)
						.requestMatchers(HttpMethod.HEAD, "/family/shopping-list")
								.hasAuthority(SecurityAuthorities.SHOPPING_READ)
						.requestMatchers(HttpMethod.POST, "/family/shopping-list/items", "/family/shopping-list/items/**")
								.hasAuthority(SecurityAuthorities.SHOPPING_WRITE)
						.requestMatchers(HttpMethod.PUT, "/family/shopping-list/items", "/family/shopping-list/items/**")
								.hasAuthority(SecurityAuthorities.SHOPPING_WRITE)
						.requestMatchers(HttpMethod.PATCH, "/family/shopping-list/items", "/family/shopping-list/items/**")
								.hasAuthority(SecurityAuthorities.SHOPPING_WRITE)
						.requestMatchers("/family/shopping-list", "/family/shopping-list/**").denyAll()
						.requestMatchers(HttpMethod.GET, "/family/tasks/new", "/family/tasks/*/edit")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers(HttpMethod.HEAD, "/family/tasks/new", "/family/tasks/*/edit")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers(HttpMethod.GET, "/family/tasks", "/family/tasks/**")
								.hasAuthority(SecurityAuthorities.BOARD_READ)
						.requestMatchers(HttpMethod.HEAD, "/family/tasks", "/family/tasks/**")
								.hasAuthority(SecurityAuthorities.BOARD_READ)
						.requestMatchers(HttpMethod.POST, "/family/tasks", "/family/tasks/**")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers(HttpMethod.PUT, "/family/tasks", "/family/tasks/**")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers(HttpMethod.PATCH, "/family/tasks", "/family/tasks/**")
								.hasAuthority(SecurityAuthorities.BOARD_WRITE)
						.requestMatchers("/family/tasks", "/family/tasks/**").denyAll()
						.anyRequest().authenticated())
				.formLogin(form -> form
						.loginPage("/login")
						.defaultSuccessUrl("/", true)
						.permitAll())
				.logout(logout -> logout
						.logoutSuccessUrl("/login?logout")
						.permitAll())
				.sessionManagement(session -> session
						.maximumSessions(-1)
						.expiredUrl("/login?expired")
						.sessionRegistry(sessionRegistry()))
				.addFilterAfter(new PasswordChangeRequiredFilter(), UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

	@Bean
	SessionRegistry sessionRegistry() {
		return new SessionRegistryImpl();
	}

	@Bean
	HttpSessionEventPublisher httpSessionEventPublisher() {
		return new HttpSessionEventPublisher();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}

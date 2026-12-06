package it.homehub.core.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class PasswordChangeRequiredFilter extends OncePerRequestFilter {

	private static final SimpleGrantedAuthority REQUIRED_AUTHORITY =
			new SimpleGrantedAuthority(SecurityAuthorities.PASSWORD_CHANGE_REQUIRED);

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		String path = request.getRequestURI().substring(request.getContextPath().length());
		if (authentication != null
				&& authentication.isAuthenticated()
				&& authentication.getAuthorities().contains(REQUIRED_AUTHORITY)
				&& !isAllowedDuringPasswordChange(path)) {
			response.sendRedirect(request.getContextPath() + "/account/password");
			return;
		}
		filterChain.doFilter(request, response);
	}

	private boolean isAllowedDuringPasswordChange(String path) {
		return "/account/password".equals(path)
				|| "/logout".equals(path)
				|| "/favicon.ico".equals(path)
				|| path.startsWith("/css/")
				|| path.startsWith("/js/")
				|| path.startsWith("/images/");
	}
}

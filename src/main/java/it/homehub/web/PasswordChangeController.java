package it.homehub.web;

import java.nio.charset.StandardCharsets;

import it.homehub.core.security.SecurityAuthorities;
import it.homehub.core.users.PasswordChangeException;
import it.homehub.core.users.PasswordChangeRequest;
import it.homehub.core.users.PasswordChangeService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Controller
public class PasswordChangeController {

	private final PasswordChangeService passwordChangeService;
	private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

	public PasswordChangeController(PasswordChangeService passwordChangeService) {
		this.passwordChangeService = passwordChangeService;
	}

	@GetMapping("/account/password")
	public String changePasswordForm(Authentication authentication, Model model) {
		model.addAttribute("changeRequired", hasPasswordChangeRequirement(authentication));
		model.addAttribute("passwordForm", new PasswordChangeRequest());
		return "account/change-password";
	}

	@PostMapping("/account/password")
	public String changePassword(
			@Valid @ModelAttribute("passwordForm") PasswordChangeRequest request,
			BindingResult bindingResult,
			Authentication authentication,
			Model model,
			HttpServletRequest httpRequest,
			HttpServletResponse httpResponse,
			RedirectAttributes redirectAttributes) {
		if (request.getNewPassword() != null
				&& request.getNewPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
			bindingResult.rejectValue("newPassword", "length", "La password non può superare 72 byte UTF-8.");
		}
		if (request.getNewPassword() != null
				&& request.getConfirmPassword() != null
				&& !request.getNewPassword().equals(request.getConfirmPassword())) {
			bindingResult.rejectValue("confirmPassword", "mismatch", "Le password inserite non coincidono.");
		}
		if (!bindingResult.hasErrors()) {
			try {
				UserDetails user = (UserDetails) authentication.getPrincipal();
				passwordChangeService.changePassword(
						user.getUsername(),
						request.getCurrentPassword(),
						request.getNewPassword());
				logoutHandler.logout(httpRequest, httpResponse, authentication);
				redirectAttributes.addFlashAttribute("successMessage", "Password aggiornata. Accedi con la nuova password.");
				return "redirect:/login?passwordChanged";
			}
			catch (PasswordChangeException exception) {
				bindingResult.rejectValue(exception.getField(), "invalid", exception.getMessage());
			}
		}

		request.clearPasswords();
		model.addAttribute("changeRequired", hasPasswordChangeRequirement(authentication));
		return "account/change-password";
	}

	private static boolean hasPasswordChangeRequirement(Authentication authentication) {
		return authentication.getAuthorities().stream()
				.anyMatch(authority -> SecurityAuthorities.PASSWORD_CHANGE_REQUIRED.equals(authority.getAuthority()));
	}
}

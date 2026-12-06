package it.homehub.web;

import java.nio.charset.StandardCharsets;

import it.homehub.core.users.DuplicateUserFieldException;
import it.homehub.core.users.UserCreationRequest;
import it.homehub.core.users.UserManagementService;
import it.homehub.core.users.UserRole;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminUserController {

	private final UserManagementService userManagementService;

	public AdminUserController(UserManagementService userManagementService) {
		this.userManagementService = userManagementService;
	}

	@GetMapping("/admin/users")
	public String users(Model model) {
		addPageData(model);
		return "admin/users";
	}

	@PostMapping("/admin/users")
	public String createUser(
			@Valid @ModelAttribute("userForm") UserCreationRequest request,
			BindingResult bindingResult,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (!bindingResult.hasFieldErrors("password")
				&& request.getPassword() != null
				&& request.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
			bindingResult.rejectValue("password", "length", "La password non può superare 72 byte UTF-8.");
		}
		if (!bindingResult.hasErrors()) {
			try {
				userManagementService.createUser(request);
				redirectAttributes.addFlashAttribute("successMessage", "Utente creato correttamente.");
				return "redirect:/admin/users";
			}
			catch (DuplicateUserFieldException exception) {
				bindingResult.rejectValue("username".equals(exception.getField()) ? "username" : "email",
						"duplicate",
						exception.getMessage());
			}
		}

		request.setPassword("");
		addPageData(model);
		return "admin/users";
	}

	private void addPageData(Model model) {
		model.addAttribute("users", userManagementService.findAllUsers());
		model.addAttribute("roles", UserRole.values());
		if (!model.containsAttribute("userForm")) {
			model.addAttribute("userForm", new UserCreationRequest());
		}
	}
}

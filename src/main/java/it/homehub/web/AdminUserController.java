package it.homehub.web;

import it.homehub.core.users.DuplicateUserFieldException;
import it.homehub.core.users.UserAccountException;
import it.homehub.core.users.UserCreationRequest;
import it.homehub.core.users.UserManagementService;
import it.homehub.core.users.UserRole;
import it.homehub.core.users.UserUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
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
		addListPageData(model);
		return "admin/users";
	}

	@PostMapping("/admin/users")
	public String createUser(
			@Valid @ModelAttribute("userForm") UserCreationRequest request,
			BindingResult bindingResult,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (!bindingResult.hasErrors()) {
			try {
				String temporaryPassword = userManagementService.createUser(request);
				redirectAttributes.addFlashAttribute("temporaryPassword", temporaryPassword);
				redirectAttributes.addFlashAttribute("successMessage", "Account creato. Comunica la password temporanea fuori banda.");
				return "redirect:/admin/users";
			}
			catch (DuplicateUserFieldException exception) {
				bindingResult.rejectValue(exception.getField(), "duplicate", exception.getMessage());
			}
		}

		addListPageData(model);
		return "admin/users";
	}

	@GetMapping("/admin/users/{id}/edit")
	public String editUser(@PathVariable Long id, Model model) {
		addEditPageData(id, model, null);
		return "admin/user-edit";
	}

	@PostMapping("/admin/users/{id}")
	public String updateUser(
			@PathVariable Long id,
			@Valid @ModelAttribute("userForm") UserUpdateRequest request,
			BindingResult bindingResult,
			@AuthenticationPrincipal UserDetails actor,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (!bindingResult.hasErrors()) {
			try {
				userManagementService.updateUser(id, request, actor.getUsername());
				redirectAttributes.addFlashAttribute("successMessage", "Account aggiornato.");
				return "redirect:/admin/users/" + id + "/edit";
			}
			catch (DuplicateUserFieldException exception) {
				bindingResult.rejectValue(exception.getField(), "duplicate", exception.getMessage());
			}
			catch (UserAccountException exception) {
				if (exception.getField() == null) {
					redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
					return "redirect:/admin/users";
				}
				bindingResult.rejectValue(exception.getField(), "invalid", exception.getMessage());
			}
		}

		addEditPageData(id, model, request);
		return "admin/user-edit";
	}

	@PostMapping("/admin/users/{id}/reset-password")
	public String resetPassword(
			@PathVariable Long id,
			@AuthenticationPrincipal UserDetails actor,
			RedirectAttributes redirectAttributes) {
		try {
			String temporaryPassword = userManagementService.resetPassword(id, actor.getUsername());
			redirectAttributes.addFlashAttribute("temporaryPassword", temporaryPassword);
			redirectAttributes.addFlashAttribute("successMessage", "Password temporanea generata. Comunicala fuori banda.");
		}
		catch (UserAccountException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
		}
		return "redirect:/admin/users/" + id + "/edit";
	}

	private void addListPageData(Model model) {
		model.addAttribute("users", userManagementService.findAllUsers());
		model.addAttribute("roles", UserRole.values());
		if (!model.containsAttribute("userForm")) {
			model.addAttribute("userForm", new UserCreationRequest());
		}
	}

	private void addEditPageData(Long id, Model model, UserUpdateRequest submittedForm) {
		UserManagementService.UserSummary account = userManagementService.findUser(id);
		UserUpdateRequest form = submittedForm;
		if (form == null) {
			form = new UserUpdateRequest();
			form.setDisplayName(account.displayName());
			form.setEmail(account.email());
			form.setEnabled(account.enabled());
			account.roles().stream()
					.filter(role -> "MEMBER".equals(role) || "GUEST".equals(role))
					.findFirst()
					.map(UserRole::valueOf)
					.ifPresent(form::setRole);
		}

		model.addAttribute("account", account);
		model.addAttribute("roles", UserRole.values());
		model.addAttribute("userForm", form);
	}
}

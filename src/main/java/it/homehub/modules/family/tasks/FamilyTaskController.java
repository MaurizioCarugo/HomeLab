package it.homehub.modules.family.tasks;

import it.homehub.core.security.SecurityAuthorities;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import jakarta.validation.Valid;

@Controller
public class FamilyTaskController {

	private final FamilyTaskService familyTaskService;

	public FamilyTaskController(FamilyTaskService familyTaskService) {
		this.familyTaskService = familyTaskService;
	}

	@GetMapping("/family/tasks")
	public String tasks(Authentication authentication, Model model) {
		model.addAttribute("tasks", familyTaskService.findAll());
		model.addAttribute("canWrite", hasBoardWrite(authentication));
		return "family/tasks/list";
	}

	@GetMapping("/family/tasks/new")
	public String newTask(Model model) {
		addFormData(model, new FamilyTaskForm(), null);
		return "family/tasks/form";
	}

	@PostMapping("/family/tasks")
	public String createTask(
			@Valid @ModelAttribute("taskForm") FamilyTaskForm form,
			BindingResult bindingResult,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (!bindingResult.hasErrors()) {
			try {
				familyTaskService.create(form);
				redirectAttributes.addFlashAttribute("successMessage", "Attività creata.");
				return "redirect:/family/tasks";
			}
			catch (TaskOperationException exception) {
				reject(exception, bindingResult);
			}
		}
		addFormData(model, form, null);
		return "family/tasks/form";
	}

	@GetMapping("/family/tasks/{id}/edit")
	public String editTask(
			@PathVariable Long id,
			Model model,
			RedirectAttributes redirectAttributes) {
		try {
			addFormData(model, familyTaskService.findForm(id), id);
			return "family/tasks/form";
		}
		catch (TaskOperationException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
			return "redirect:/family/tasks";
		}
	}

	@PostMapping("/family/tasks/{id}")
	public String updateTask(
			@PathVariable Long id,
			@Valid @ModelAttribute("taskForm") FamilyTaskForm form,
			BindingResult bindingResult,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (!bindingResult.hasErrors()) {
			try {
				familyTaskService.update(id, form);
				redirectAttributes.addFlashAttribute("successMessage", "Attività aggiornata.");
				return "redirect:/family/tasks";
			}
			catch (TaskOperationException exception) {
				reject(exception, bindingResult);
			}
		}
		addFormData(model, form, id);
		return "family/tasks/form";
	}

	@PostMapping("/family/tasks/{id}/complete")
	public String completeTask(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		try {
			familyTaskService.complete(id);
			redirectAttributes.addFlashAttribute("successMessage", "Attività completata.");
		}
		catch (TaskOperationException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
		}
		return "redirect:/family/tasks";
	}

	private void addFormData(Model model, FamilyTaskForm form, Long taskId) {
		model.addAttribute("taskForm", form);
		model.addAttribute("assignees", familyTaskService.findAssignees());
		model.addAttribute("frequencies", TaskFrequency.values());
		model.addAttribute("taskId", taskId);
	}

	private static boolean hasBoardWrite(Authentication authentication) {
		return authentication != null && authentication.getAuthorities().stream()
				.anyMatch(authority -> SecurityAuthorities.BOARD_WRITE.equals(authority.getAuthority()));
	}

	private static void reject(TaskOperationException exception, BindingResult bindingResult) {
		if (exception.getField() == null) {
			bindingResult.reject("task.invalid", exception.getMessage());
		}
		else {
			bindingResult.rejectValue(exception.getField(), "invalid", exception.getMessage());
		}
	}
}

package it.homehub.web;

import java.time.LocalDate;
import java.time.ZoneOffset;

import it.homehub.modules.family.tasks.FamilyTaskService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

	private final FamilyTaskService familyTaskService;

	public HomeController(FamilyTaskService familyTaskService) {
		this.familyTaskService = familyTaskService;
	}

	@GetMapping("/")
	public String home(Model model) {
		model.addAttribute(
				"taskSummary",
				familyTaskService.summarizeOpenTasks(LocalDate.now(ZoneOffset.UTC)));
		return "home";
	}

	@GetMapping("/admin")
	public String admin() {
		return "admin";
	}
}

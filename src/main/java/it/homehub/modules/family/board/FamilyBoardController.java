package it.homehub.modules.family.board;

import java.time.LocalDate;
import java.time.ZoneOffset;

import it.homehub.core.security.SecurityAuthorities;
import it.homehub.modules.family.tasks.FamilyTaskService;
import it.homehub.modules.family.tasks.FamilyTaskSummary;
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
public class FamilyBoardController {

	private final FamilyNoteService familyNoteService;
	private final FamilyTaskService familyTaskService;

	public FamilyBoardController(FamilyNoteService familyNoteService, FamilyTaskService familyTaskService) {
		this.familyNoteService = familyNoteService;
		this.familyTaskService = familyTaskService;
	}

	@GetMapping("/family/board")
	public String board(Authentication authentication, Model model) {
		FamilyTaskSummary taskSummary = familyTaskService.summarizeOpenTasks(LocalDate.now(ZoneOffset.UTC));
		model.addAttribute("notes", familyNoteService.findActive());
		model.addAttribute("tasks", familyTaskService.findAll());
		model.addAttribute("taskSummary", taskSummary);
		model.addAttribute("openTaskCount", taskSummary.openCount());
		model.addAttribute("canWrite", hasBoardWrite(authentication));
		return "family/board";
	}

	@GetMapping("/family/board/notes/archived")
	public String archivedNotes(Authentication authentication, Model model) {
		model.addAttribute("notes", familyNoteService.findArchived());
		model.addAttribute("canWrite", hasBoardWrite(authentication));
		return "family/board/notes-archived";
	}

	@GetMapping("/family/board/notes/new")
	public String newNote(Model model) {
		addFormData(model, new FamilyNoteForm(), null);
		return "family/board/note-form";
	}

	@PostMapping("/family/board/notes")
	public String createNote(
			@Valid @ModelAttribute("noteForm") FamilyNoteForm form,
			BindingResult bindingResult,
			Authentication authentication,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (!bindingResult.hasErrors()) {
			familyNoteService.create(form, authentication.getName());
			redirectAttributes.addFlashAttribute("successMessage", "Nota creata.");
			return "redirect:/family/board";
		}
		addFormData(model, form, null);
		return "family/board/note-form";
	}

	@GetMapping("/family/board/notes/{id}/edit")
	public String editNote(
			@PathVariable Long id,
			Model model,
			RedirectAttributes redirectAttributes) {
		try {
			addFormData(model, familyNoteService.findForm(id), id);
			return "family/board/note-form";
		}
		catch (FamilyNoteNotFoundException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
			return "redirect:/family/board";
		}
	}

	@PostMapping("/family/board/notes/{id}")
	public String updateNote(
			@PathVariable Long id,
			@Valid @ModelAttribute("noteForm") FamilyNoteForm form,
			BindingResult bindingResult,
			Model model,
			RedirectAttributes redirectAttributes) {
		if (!bindingResult.hasErrors()) {
			try {
				familyNoteService.update(id, form);
				redirectAttributes.addFlashAttribute("successMessage", "Nota aggiornata.");
				return "redirect:/family/board";
			}
			catch (FamilyNoteNotFoundException exception) {
				bindingResult.reject("note.notFound", exception.getMessage());
			}
		}
		addFormData(model, form, id);
		return "family/board/note-form";
	}

	@PostMapping("/family/board/notes/{id}/archive")
	public String archiveNote(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		try {
			familyNoteService.archive(id);
			redirectAttributes.addFlashAttribute("successMessage", "Nota archiviata.");
		}
		catch (FamilyNoteNotFoundException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
		}
		return "redirect:/family/board";
	}

	@PostMapping("/family/board/notes/{id}/restore")
	public String restoreNote(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		try {
			familyNoteService.restore(id);
			redirectAttributes.addFlashAttribute("successMessage", "Nota ripristinata.");
		}
		catch (FamilyNoteNotFoundException exception) {
			redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
		}
		return "redirect:/family/board/notes/archived";
	}

	private static void addFormData(Model model, FamilyNoteForm form, Long noteId) {
		model.addAttribute("noteForm", form);
		model.addAttribute("noteId", noteId);
	}

	private static boolean hasBoardWrite(Authentication authentication) {
		return authentication != null && authentication.getAuthorities().stream()
				.anyMatch(authority -> SecurityAuthorities.BOARD_WRITE.equals(authority.getAuthority()));
	}
}

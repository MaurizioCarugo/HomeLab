package it.homehub.modules.family.tasks;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class FamilyTaskForm {

	@NotBlank(message = "Inserisci il titolo.")
	@Size(max = 160, message = "Il titolo non può superare 160 caratteri.")
	private String title;

	@Size(max = 5000, message = "La descrizione non può superare 5000 caratteri.")
	private String description;

	@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
	private LocalDate dueDate;

	private Long assignedUserId;

	private TaskFrequency recurrenceFrequency;

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public LocalDate getDueDate() {
		return dueDate;
	}

	public void setDueDate(LocalDate dueDate) {
		this.dueDate = dueDate;
	}

	public Long getAssignedUserId() {
		return assignedUserId;
	}

	public void setAssignedUserId(Long assignedUserId) {
		this.assignedUserId = assignedUserId;
	}

	public TaskFrequency getRecurrenceFrequency() {
		return recurrenceFrequency;
	}

	public void setRecurrenceFrequency(TaskFrequency recurrenceFrequency) {
		this.recurrenceFrequency = recurrenceFrequency;
	}
}

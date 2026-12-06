package it.homehub.modules.family.tasks;

import java.time.LocalDate;

public record FamilyTaskView(
		Long id,
		String title,
		String description,
		LocalDate dueDate,
		TaskStatus status,
		String assigneeName,
		TaskFrequency recurrenceFrequency) {
}

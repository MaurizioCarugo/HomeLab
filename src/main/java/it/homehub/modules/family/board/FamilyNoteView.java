package it.homehub.modules.family.board;

import java.time.LocalDateTime;

public record FamilyNoteView(
		Long id,
		String title,
		String content,
		boolean highlighted,
		boolean archived,
		String authorName,
		LocalDateTime createdAt,
		LocalDateTime updatedAt) {
}

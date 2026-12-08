package it.homehub.modules.family.shopping;

import java.time.LocalDateTime;

public record ShoppingItemView(
		Long id,
		String name,
		boolean purchased,
		LocalDateTime createdAt,
		LocalDateTime updatedAt) {
}

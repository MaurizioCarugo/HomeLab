package it.homehub.modules.family.board;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class FamilyNoteForm {

	@NotBlank(message = "Inserisci il titolo.")
	@Size(max = 160, message = "Il titolo non può superare 160 caratteri.")
	private String title;

	@Size(max = 5000, message = "Il contenuto non può superare 5000 caratteri.")
	private String content;

	private boolean highlighted;

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public boolean isHighlighted() {
		return highlighted;
	}

	public void setHighlighted(boolean highlighted) {
		this.highlighted = highlighted;
	}
}

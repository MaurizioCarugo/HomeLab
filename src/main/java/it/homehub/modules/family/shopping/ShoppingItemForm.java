package it.homehub.modules.family.shopping;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ShoppingItemForm {

	@NotBlank(message = "Inserisci il nome del prodotto.")
	@Size(max = 160, message = "Il nome non può superare 160 caratteri.")
	private String name;

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}
}

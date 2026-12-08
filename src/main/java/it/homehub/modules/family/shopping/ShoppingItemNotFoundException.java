package it.homehub.modules.family.shopping;

public class ShoppingItemNotFoundException extends RuntimeException {

	public ShoppingItemNotFoundException(Long id) {
		super("Il prodotto richiesto non è più presente nella lista.");
	}
}

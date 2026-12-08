package it.homehub.modules.family.board;

public class FamilyNoteNotFoundException extends RuntimeException {

	public FamilyNoteNotFoundException(Long id) {
		super("La nota richiesta non esiste più.");
	}
}

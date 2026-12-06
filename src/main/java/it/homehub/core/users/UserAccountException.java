package it.homehub.core.users;

public class UserAccountException extends RuntimeException {

	private final String field;

	public UserAccountException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}
}

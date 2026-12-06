package it.homehub.modules.family.tasks;

public class TaskOperationException extends RuntimeException {

	private final String field;

	public TaskOperationException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}
}

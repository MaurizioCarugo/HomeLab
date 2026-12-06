package it.homehub.modules.family.tasks;

public enum TaskStatus {
	OPEN("Aperta"),
	COMPLETED("Completata");

	private final String label;

	TaskStatus(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}

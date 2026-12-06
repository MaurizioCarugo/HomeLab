package it.homehub.modules.family.tasks;

public enum TaskFrequency {
	DAILY("Ogni giorno"),
	WEEKLY("Ogni settimana"),
	MONTHLY("Ogni mese");

	private final String label;

	TaskFrequency(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}

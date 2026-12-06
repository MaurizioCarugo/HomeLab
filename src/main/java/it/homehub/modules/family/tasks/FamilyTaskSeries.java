package it.homehub.modules.family.tasks;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "family_task_series")
public class FamilyTaskSeries {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "recurrence_frequency", length = 16)
	private TaskFrequency recurrenceFrequency;

	@Column(name = "monthly_anchor_day")
	private Integer monthlyAnchorDay;

	@Column(nullable = false)
	private boolean active;

	protected FamilyTaskSeries() {
	}

	public FamilyTaskSeries(TaskFrequency recurrenceFrequency, Integer monthlyAnchorDay) {
		updateRecurrence(recurrenceFrequency, monthlyAnchorDay);
	}

	public void updateRecurrence(TaskFrequency recurrenceFrequency, Integer monthlyAnchorDay) {
		this.recurrenceFrequency = recurrenceFrequency;
		this.monthlyAnchorDay = recurrenceFrequency == TaskFrequency.MONTHLY ? monthlyAnchorDay : null;
		this.active = recurrenceFrequency != null;
	}

	public Long getId() {
		return id;
	}

	public TaskFrequency getRecurrenceFrequency() {
		return recurrenceFrequency;
	}

	public Integer getMonthlyAnchorDay() {
		return monthlyAnchorDay;
	}

	public boolean isActive() {
		return active;
	}
}

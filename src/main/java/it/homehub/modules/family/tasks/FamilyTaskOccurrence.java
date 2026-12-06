package it.homehub.modules.family.tasks;

import java.time.LocalDate;
import java.time.LocalDateTime;

import it.homehub.core.users.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "family_task_occurrences", uniqueConstraints = {
		@UniqueConstraint(name = "uq_family_task_occurrences_sequence", columnNames = {"series_id", "sequence_number"})
})
public class FamilyTaskOccurrence {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "series_id", nullable = false)
	private FamilyTaskSeries series;

	@Column(name = "sequence_number", nullable = false)
	private int sequenceNumber;

	@Column(nullable = false, length = 160)
	private String title;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(name = "due_date")
	private LocalDate dueDate;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private TaskStatus status = TaskStatus.OPEN;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "assigned_user_id")
	private User assignedUser;

	@Column(name = "completed_at")
	private LocalDateTime completedAt;

	protected FamilyTaskOccurrence() {
	}

	public FamilyTaskOccurrence(
			FamilyTaskSeries series,
			int sequenceNumber,
			String title,
			String description,
			LocalDate dueDate,
			User assignedUser) {
		this.series = series;
		this.sequenceNumber = sequenceNumber;
		this.title = title;
		this.description = description;
		this.dueDate = dueDate;
		this.assignedUser = assignedUser;
	}

	public void update(String title, String description, LocalDate dueDate, User assignedUser) {
		this.title = title;
		this.description = description;
		this.dueDate = dueDate;
		this.assignedUser = assignedUser;
	}

	public void complete(LocalDateTime completedAt) {
		this.status = TaskStatus.COMPLETED;
		this.completedAt = completedAt;
	}

	public FamilyTaskOccurrence nextOccurrence(LocalDate nextDueDate) {
		return new FamilyTaskOccurrence(
				series,
				sequenceNumber + 1,
				title,
				description,
				nextDueDate,
				assignedUser);
	}

	public Long getId() {
		return id;
	}

	public FamilyTaskSeries getSeries() {
		return series;
	}

	public int getSequenceNumber() {
		return sequenceNumber;
	}

	public String getTitle() {
		return title;
	}

	public String getDescription() {
		return description;
	}

	public LocalDate getDueDate() {
		return dueDate;
	}

	public TaskStatus getStatus() {
		return status;
	}

	public User getAssignedUser() {
		return assignedUser;
	}

	public LocalDateTime getCompletedAt() {
		return completedAt;
	}
}

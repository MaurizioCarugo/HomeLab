package it.homehub.modules.family.tasks;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import it.homehub.core.users.Role;
import it.homehub.core.users.User;
import it.homehub.core.users.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class FamilyTaskService {

	private static final Set<String> ASSIGNEE_ROLES = Set.of("MEMBER", "ADMIN");

	private final FamilyTaskOccurrenceRepository occurrenceRepository;
	private final FamilyTaskSeriesRepository seriesRepository;
	private final UserRepository userRepository;

	public FamilyTaskService(
			FamilyTaskOccurrenceRepository occurrenceRepository,
			FamilyTaskSeriesRepository seriesRepository,
			UserRepository userRepository) {
		this.occurrenceRepository = occurrenceRepository;
		this.seriesRepository = seriesRepository;
		this.userRepository = userRepository;
	}

	@Transactional(readOnly = true)
	public List<FamilyTaskView> findAll() {
		return occurrenceRepository.findAllByOrderByIdAsc().stream()
				.sorted(Comparator
						.comparing((FamilyTaskOccurrence occurrence) -> occurrence.getStatus() == TaskStatus.COMPLETED)
						.thenComparing(
								FamilyTaskOccurrence::getDueDate,
								Comparator.nullsLast(Comparator.naturalOrder()))
						.thenComparing(FamilyTaskOccurrence::getId))
				.map(FamilyTaskService::toView)
				.toList();
	}

	@Transactional(readOnly = true)
	public FamilyTaskSummary summarizeOpenTasks(LocalDate today) {
		List<FamilyTaskView> dueTasks = occurrenceRepository
				.findTop5ByStatusAndDueDateLessThanEqualOrderByDueDateAscIdAsc(
						TaskStatus.OPEN,
						today.plusDays(7))
				.stream()
				.map(FamilyTaskService::toView)
				.toList();
		return new FamilyTaskSummary(occurrenceRepository.countByStatus(TaskStatus.OPEN), dueTasks);
	}

	@Transactional(readOnly = true)
	public List<TaskAssigneeOption> findAssignees() {
		return userRepository.findEnabledUsersWithRoles(ASSIGNEE_ROLES).stream()
				.map(user -> new TaskAssigneeOption(user.getId(), user.getDisplayName(), user.getUsername()))
				.toList();
	}

	@Transactional(readOnly = true)
	public FamilyTaskForm findForm(Long id) {
		FamilyTaskOccurrence occurrence = findOccurrence(id);
		if (occurrence.getStatus() == TaskStatus.COMPLETED) {
			throw new TaskOperationException(null, "Le attività completate non possono essere modificate.");
		}

		FamilyTaskForm form = new FamilyTaskForm();
		form.setTitle(occurrence.getTitle());
		form.setDescription(occurrence.getDescription());
		form.setDueDate(occurrence.getDueDate());
		if (occurrence.getAssignedUser() != null) {
			form.setAssignedUserId(occurrence.getAssignedUser().getId());
		}
		if (occurrence.getSeries().isActive()) {
			form.setRecurrenceFrequency(occurrence.getSeries().getRecurrenceFrequency());
		}
		return form;
	}

	@Transactional
	public Long create(FamilyTaskForm form) {
		validateRecurrence(form);
		User assignee = findAssignee(form.getAssignedUserId());
		Integer monthlyAnchorDay = monthlyAnchorDay(form.getRecurrenceFrequency(), form.getDueDate());
		FamilyTaskSeries series = seriesRepository.save(
				new FamilyTaskSeries(form.getRecurrenceFrequency(), monthlyAnchorDay));
		FamilyTaskOccurrence occurrence = new FamilyTaskOccurrence(
				series,
				1,
				form.getTitle().trim(),
				normalizeDescription(form.getDescription()),
				form.getDueDate(),
				assignee);
		return occurrenceRepository.save(occurrence).getId();
	}

	@Transactional
	public void update(Long id, FamilyTaskForm form) {
		validateRecurrence(form);
		FamilyTaskOccurrence occurrence = occurrenceRepository.findByIdForUpdate(id)
				.orElseThrow(() -> new TaskNotFoundException(id));
		FamilyTaskSeries series = seriesRepository.findByIdForUpdate(occurrence.getSeries().getId())
				.orElseThrow(() -> new TaskNotFoundException(id));
		if (occurrence.getStatus() == TaskStatus.COMPLETED) {
			throw new TaskOperationException(null, "Le attività completate non possono essere modificate.");
		}

		User assignee = findAssignee(form.getAssignedUserId());
		Integer monthlyAnchorDay = monthlyAnchorDay(
				form.getRecurrenceFrequency(),
				form.getDueDate(),
				series,
				occurrence.getDueDate());
		occurrence.update(
				form.getTitle().trim(),
				normalizeDescription(form.getDescription()),
				form.getDueDate(),
				assignee);
		series.updateRecurrence(
				form.getRecurrenceFrequency(),
				monthlyAnchorDay);
	}

	@Transactional
	public void complete(Long id) {
		FamilyTaskOccurrence occurrence = occurrenceRepository.findByIdForUpdate(id)
				.orElseThrow(() -> new TaskNotFoundException(id));
		FamilyTaskSeries series = seriesRepository.findByIdForUpdate(occurrence.getSeries().getId())
				.orElseThrow(() -> new TaskNotFoundException(id));
		if (occurrence.getStatus() == TaskStatus.COMPLETED) {
			throw new TaskOperationException(null, "L'attività è già stata completata.");
		}

		occurrence.complete(LocalDateTime.now(ZoneOffset.UTC));
		if (series.isActive() && series.getRecurrenceFrequency() != null) {
			if (occurrence.getDueDate() == null) {
				throw new IllegalStateException("Recurring task occurrence has no due date.");
			}
			LocalDate nextDueDate = nextDueDate(
					occurrence.getDueDate(),
					series.getRecurrenceFrequency(),
					series.getMonthlyAnchorDay());
			int nextSequence = occurrence.getSequenceNumber() + 1;
			if (occurrenceRepository.findBySeriesIdAndSequenceNumber(series.getId(), nextSequence).isPresent()) {
				throw new IllegalStateException("The next task occurrence already exists.");
			}
			occurrenceRepository.save(occurrence.nextOccurrence(nextDueDate));
		}
	}

	private FamilyTaskOccurrence findOccurrence(Long id) {
		return occurrenceRepository.findByIdWithSeriesAndAssignee(id)
				.orElseThrow(() -> new TaskNotFoundException(id));
	}

	private User findAssignee(Long assigneeId) {
		if (assigneeId == null) {
			return null;
		}
		User assignee = userRepository.findByIdWithRolesAndPermissions(assigneeId)
				.orElseThrow(() -> new TaskOperationException("assignedUserId", "L'assegnatario selezionato non esiste."));
		if (!assignee.isEnabled() || assignee.getRoles().stream().map(Role::getCode).noneMatch(ASSIGNEE_ROLES::contains)) {
			throw new TaskOperationException(
					"assignedUserId",
					"Seleziona un account attivo con ruolo MEMBER o ADMIN.");
		}
		return assignee;
	}

	private static void validateRecurrence(FamilyTaskForm form) {
		if (form.getRecurrenceFrequency() != null && form.getDueDate() == null) {
			throw new TaskOperationException("dueDate", "Le attività ricorrenti richiedono una scadenza.");
		}
	}

	private static Integer monthlyAnchorDay(TaskFrequency frequency, LocalDate dueDate) {
		return frequency == TaskFrequency.MONTHLY ? dueDate.getDayOfMonth() : null;
	}

	private static Integer monthlyAnchorDay(
			TaskFrequency frequency,
			LocalDate dueDate,
			FamilyTaskSeries series,
			LocalDate previousDueDate) {
		if (frequency != TaskFrequency.MONTHLY) {
			return null;
		}
		if (series.getRecurrenceFrequency() == TaskFrequency.MONTHLY
				&& dueDate.equals(previousDueDate)) {
			return series.getMonthlyAnchorDay();
		}
		return dueDate.getDayOfMonth();
	}

	private static LocalDate nextDueDate(LocalDate dueDate, TaskFrequency frequency, Integer monthlyAnchorDay) {
		return switch (frequency) {
			case DAILY -> dueDate.plusDays(1);
			case WEEKLY -> dueDate.plusWeeks(1);
			case MONTHLY -> {
				YearMonth nextMonth = YearMonth.from(dueDate).plusMonths(1);
				int day = Math.min(monthlyAnchorDay, nextMonth.lengthOfMonth());
				yield nextMonth.atDay(day);
			}
		};
	}

	private static String normalizeDescription(String description) {
		return StringUtils.hasText(description) ? description.trim() : null;
	}

	private static FamilyTaskView toView(FamilyTaskOccurrence occurrence) {
		return new FamilyTaskView(
				occurrence.getId(),
				occurrence.getTitle(),
				occurrence.getDescription(),
				occurrence.getDueDate(),
				occurrence.getStatus(),
				occurrence.getAssignedUser() == null ? null : occurrence.getAssignedUser().getDisplayName(),
				occurrence.getSeries().isActive() ? occurrence.getSeries().getRecurrenceFrequency() : null);
	}
}

package it.homehub.modules.family.tasks;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FamilyTaskOccurrenceRepository extends JpaRepository<FamilyTaskOccurrence, Long> {

	@EntityGraph(attributePaths = {"series", "assignedUser"})
	List<FamilyTaskOccurrence> findAllByOrderByIdAsc();

	long countByStatus(TaskStatus status);

	@EntityGraph(attributePaths = {"series", "assignedUser"})
	List<FamilyTaskOccurrence> findTop5ByStatusAndDueDateLessThanEqualOrderByDueDateAscIdAsc(
			TaskStatus status,
			LocalDate dueDate);

	@EntityGraph(attributePaths = {"series", "assignedUser"})
	@Query("select occurrence from FamilyTaskOccurrence occurrence where occurrence.id = :id")
	Optional<FamilyTaskOccurrence> findByIdWithSeriesAndAssignee(@Param("id") Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select occurrence from FamilyTaskOccurrence occurrence where occurrence.id = :id")
	Optional<FamilyTaskOccurrence> findByIdForUpdate(@Param("id") Long id);

	Optional<FamilyTaskOccurrence> findBySeriesIdAndSequenceNumber(Long seriesId, int sequenceNumber);
}

package it.homehub.modules.family.tasks;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FamilyTaskSeriesRepository extends JpaRepository<FamilyTaskSeries, Long> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select series from FamilyTaskSeries series where series.id = :id")
	Optional<FamilyTaskSeries> findByIdForUpdate(@Param("id") Long id);
}

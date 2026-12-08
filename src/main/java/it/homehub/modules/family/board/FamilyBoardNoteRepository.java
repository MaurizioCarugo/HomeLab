package it.homehub.modules.family.board;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FamilyBoardNoteRepository extends JpaRepository<FamilyBoardNote, Long> {

	@EntityGraph(attributePaths = "createdBy")
	List<FamilyBoardNote> findAllByArchivedFalseOrderByHighlightedDescUpdatedAtDescIdDesc();

	@EntityGraph(attributePaths = "createdBy")
	List<FamilyBoardNote> findAllByArchivedTrueOrderByUpdatedAtDescIdDesc();

	@EntityGraph(attributePaths = "createdBy")
	Optional<FamilyBoardNote> findById(Long id);

	long countByArchivedFalse();
}

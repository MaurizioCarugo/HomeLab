package it.homehub.modules.family.board;

import java.util.List;

import it.homehub.core.users.User;
import it.homehub.core.users.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class FamilyNoteService {

	private final FamilyBoardNoteRepository noteRepository;
	private final UserRepository userRepository;

	public FamilyNoteService(FamilyBoardNoteRepository noteRepository, UserRepository userRepository) {
		this.noteRepository = noteRepository;
		this.userRepository = userRepository;
	}

	@Transactional(readOnly = true)
	public List<FamilyNoteView> findActive() {
		return noteRepository.findAllByArchivedFalseOrderByHighlightedDescUpdatedAtDescIdDesc().stream()
				.map(FamilyNoteService::toView)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<FamilyNoteView> findArchived() {
		return noteRepository.findAllByArchivedTrueOrderByUpdatedAtDescIdDesc().stream()
				.map(FamilyNoteService::toView)
				.toList();
	}

	@Transactional(readOnly = true)
	public long countActive() {
		return noteRepository.countByArchivedFalse();
	}

	@Transactional(readOnly = true)
	public FamilyNoteForm findForm(Long id) {
		FamilyBoardNote note = findNote(id);
		FamilyNoteForm form = new FamilyNoteForm();
		form.setTitle(note.getTitle());
		form.setContent(note.getContent());
		form.setHighlighted(note.isHighlighted());
		return form;
	}

	@Transactional
	public Long create(FamilyNoteForm form, String username) {
		User creator = userRepository.findByUsername(username)
				.orElseThrow(() -> new IllegalStateException("Authenticated note creator was not found."));
		FamilyBoardNote note = new FamilyBoardNote(
				form.getTitle().trim(),
				normalizeContent(form.getContent()),
				form.isHighlighted(),
				creator);
		return noteRepository.save(note).getId();
	}

	@Transactional
	public void update(Long id, FamilyNoteForm form) {
		FamilyBoardNote note = findNote(id);
		note.update(
				form.getTitle().trim(),
				normalizeContent(form.getContent()),
				form.isHighlighted());
	}

	@Transactional
	public void archive(Long id) {
		findNote(id).archive();
	}

	@Transactional
	public void restore(Long id) {
		findNote(id).restore();
	}

	private FamilyBoardNote findNote(Long id) {
		return noteRepository.findById(id).orElseThrow(() -> new FamilyNoteNotFoundException(id));
	}

	private static String normalizeContent(String content) {
		return StringUtils.hasText(content) ? content.trim() : null;
	}

	private static FamilyNoteView toView(FamilyBoardNote note) {
		return new FamilyNoteView(
				note.getId(),
				note.getTitle(),
				note.getContent(),
				note.isHighlighted(),
				note.isArchived(),
				note.getCreatedBy() == null ? null : note.getCreatedBy().getDisplayName(),
				note.getCreatedAt(),
				note.getUpdatedAt());
	}
}

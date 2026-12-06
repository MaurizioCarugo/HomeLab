package it.homehub.core.users;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

	@EntityGraph(attributePaths = "roles")
	Optional<User> findByUsername(String username);

	@EntityGraph(attributePaths = "roles")
	List<User> findAllByOrderByUsernameAsc();

	boolean existsByUsername(String username);

	boolean existsByEmail(String email);
}

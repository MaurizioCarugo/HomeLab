package it.homehub.core.users;

import java.util.List;
import java.util.Optional;
import java.util.Collection;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

	@EntityGraph(attributePaths = {"roles", "roles.permissions"})
	Optional<User> findByUsername(String username);

	@EntityGraph(attributePaths = {"roles", "roles.permissions"})
	List<User> findAllByOrderByUsernameAsc();

	@EntityGraph(attributePaths = {"roles", "roles.permissions"})
	@Query("select u from User u where u.id = :id")
	Optional<User> findByIdWithRolesAndPermissions(@Param("id") Long id);

	boolean existsByUsername(String username);

	boolean existsByEmail(String email);

	boolean existsByEmailAndIdNot(String email, Long id);

	@Query("""
			select distinct u
			from User u
			join u.roles r
			where u.enabled = true and r.code in :roleCodes
			order by u.displayName
			""")
	List<User> findEnabledUsersWithRoles(@Param("roleCodes") Collection<String> roleCodes);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select distinct u from User u join u.roles r where r.code = 'ADMIN' and u.enabled = true")
	List<User> findEnabledAdministratorsForUpdate();
}

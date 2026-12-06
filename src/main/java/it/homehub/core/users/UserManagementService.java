package it.homehub.core.users;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class UserManagementService {

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PasswordEncoder passwordEncoder;

	public UserManagementService(
			UserRepository userRepository,
			RoleRepository roleRepository,
			PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.roleRepository = roleRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional(readOnly = true)
	public List<UserSummary> findAllUsers() {
		return userRepository.findAllByOrderByUsernameAsc().stream()
				.map(user -> new UserSummary(
						user.getUsername(),
						user.getDisplayName(),
						user.getEmail(),
						user.getRoles().stream().map(Role::getCode).toList(),
						user.getCreatedAt()))
				.toList();
	}

	@Transactional
	public void createUser(UserCreationRequest request) {
		String username = request.getUsername().trim();
		String email = StringUtils.hasText(request.getEmail()) ? request.getEmail().trim() : null;
		if (userRepository.existsByUsername(username)) {
			throw new DuplicateUserFieldException("username", "Questo nome utente è già in uso.");
		}
		if (email != null && userRepository.existsByEmail(email)) {
			throw new DuplicateUserFieldException("email", "Questa email è già associata a un account.");
		}

		String roleCode = request.getRole().name();
		Role role = roleRepository.findByCode(roleCode)
				.orElseThrow(() -> new IllegalStateException("The configured " + roleCode + " role is missing."));
		User user = new User(
				username,
				request.getDisplayName().trim(),
				email,
				passwordEncoder.encode(request.getPassword()),
				Set.of(role));
		userRepository.save(user);
	}

	public record UserSummary(
			String username,
			String displayName,
			String email,
			List<String> roles,
			LocalDateTime createdAt) {
	}
}

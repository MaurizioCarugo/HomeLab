package it.homehub.core.users;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class UserManagementService {

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PasswordEncoder passwordEncoder;
	private final TemporaryPasswordGenerator temporaryPasswordGenerator;
	private final SessionRegistry sessionRegistry;

	public UserManagementService(
			UserRepository userRepository,
			RoleRepository roleRepository,
			PasswordEncoder passwordEncoder,
			TemporaryPasswordGenerator temporaryPasswordGenerator,
			SessionRegistry sessionRegistry) {
		this.userRepository = userRepository;
		this.roleRepository = roleRepository;
		this.passwordEncoder = passwordEncoder;
		this.temporaryPasswordGenerator = temporaryPasswordGenerator;
		this.sessionRegistry = sessionRegistry;
	}

	@Transactional(readOnly = true)
	public List<UserSummary> findAllUsers() {
		return userRepository.findAllByOrderByUsernameAsc().stream()
				.map(UserManagementService::toSummary)
				.toList();
	}

	@Transactional(readOnly = true)
	public UserSummary findUser(Long id) {
		return userRepository.findByIdWithRolesAndPermissions(id)
				.map(UserManagementService::toSummary)
				.orElseThrow(() -> new UserAccountException(null, "L'account richiesto non esiste."));
	}

	@Transactional
	public String createUser(UserCreationRequest request) {
		String username = request.getUsername().trim();
		String email = normalizeEmail(request.getEmail());
		if (userRepository.existsByUsername(username)) {
			throw new DuplicateUserFieldException("username", "Questo nome utente è già in uso.");
		}
		if (email != null && userRepository.existsByEmail(email)) {
			throw new DuplicateUserFieldException("email", "Questa email è già associata a un account.");
		}

		UserRole userRole = request.getRole();
		Role role = findRole(userRole);
		String temporaryPassword = temporaryPasswordGenerator.generate();
		User user = new User(
				username,
				request.getDisplayName().trim(),
				email,
				passwordEncoder.encode(temporaryPassword),
				java.util.Set.of(role));
		user.setMustChangePassword(true);
		userRepository.save(user);
		return temporaryPassword;
	}

	@Transactional
	public void updateUser(Long id, UserUpdateRequest request, String actorUsername) {
		User user = userRepository.findByIdWithRolesAndPermissions(id)
				.orElseThrow(() -> new UserAccountException(null, "L'account richiesto non esiste."));

		String email = normalizeEmail(request.getEmail());
		if (email != null && userRepository.existsByEmailAndIdNot(email, id)) {
			throw new DuplicateUserFieldException("email", "Questa email è già associata a un account.");
		}

		boolean administrator = hasRole(user, "ADMIN");
		if (administrator && request.getRole() != null) {
			throw new UserAccountException("role", "Il ruolo ADMIN non può essere modificato da questa schermata.");
		}
		if (!administrator && request.getRole() == null) {
			throw new UserAccountException("role", "Seleziona il ruolo MEMBER oppure GUEST.");
		}
		if (user.isEnabled() && !request.isEnabled() && user.getUsername().equals(actorUsername)) {
			throw new UserAccountException("enabled", "Non puoi disattivare il tuo account.");
		}
		if (administrator && user.isEnabled() && !request.isEnabled()
				&& userRepository.findEnabledAdministratorsForUpdate().size() <= 1) {
			throw new UserAccountException("enabled", "Non puoi disattivare l'ultimo amministratore attivo.");
		}

		boolean disablingAccount = user.isEnabled() && !request.isEnabled();
		user.setDisplayName(request.getDisplayName().trim());
		user.setEmail(email);
		user.setEnabled(request.isEnabled());
		if (!administrator) {
			user.replaceRole(findRole(request.getRole()));
		}
		userRepository.save(user);
		if (disablingAccount) {
			expireSessionsFor(user.getUsername());
		}
	}

	@Transactional
	public String resetPassword(Long id, String actorUsername) {
		User user = userRepository.findByIdWithRolesAndPermissions(id)
				.orElseThrow(() -> new UserAccountException(null, "L'account richiesto non esiste."));
		if (user.getUsername().equals(actorUsername)) {
			throw new UserAccountException(null, "Usa il cambio password personale per il tuo account.");
		}

		String temporaryPassword = temporaryPasswordGenerator.generate();
		user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
		user.setMustChangePassword(true);
		userRepository.save(user);
		expireSessionsFor(user.getUsername());
		return temporaryPassword;
	}

	private Role findRole(UserRole userRole) {
		return roleRepository.findByCode(userRole.name())
				.orElseThrow(() -> new IllegalStateException(
						"The configured " + userRole.name() + " role is missing."));
	}

	private static boolean hasRole(User user, String roleCode) {
		return user.getRoles().stream().anyMatch(role -> roleCode.equals(role.getCode()));
	}

	private static String normalizeEmail(String email) {
		return StringUtils.hasText(email) ? email.trim() : null;
	}

	private void expireSessionsFor(String username) {
		for (Object principal : sessionRegistry.getAllPrincipals()) {
			if (principal instanceof UserDetails userDetails
					&& username.equals(userDetails.getUsername())) {
				for (SessionInformation session : sessionRegistry.getAllSessions(principal, false)) {
					session.expireNow();
				}
			}
		}
	}

	private static UserSummary toSummary(User user) {
		return new UserSummary(
				user.getId(),
				user.getUsername(),
				user.getDisplayName(),
				user.getEmail(),
				user.getRoles().stream().map(Role::getCode).sorted().toList(),
				user.isEnabled(),
				user.isMustChangePassword(),
				hasRole(user, "ADMIN"),
				user.getCreatedAt());
	}

	public record UserSummary(
			Long id,
			String username,
			String displayName,
			String email,
			List<String> roles,
			boolean enabled,
			boolean mustChangePassword,
			boolean administrator,
			LocalDateTime createdAt) {
	}
}

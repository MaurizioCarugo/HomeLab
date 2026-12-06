package it.homehub.core.users;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordChangeService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	public PasswordChangeService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional
	public void changePassword(String username, String currentPassword, String newPassword) {
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new IllegalStateException("The authenticated account no longer exists."));
		if (!user.isEnabled() || user.isAccountLocked()) {
			throw new PasswordChangeException("currentPassword", "L'account non è attivo.");
		}
		if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
			throw new PasswordChangeException("currentPassword", "La password attuale non è corretta.");
		}
		if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
			throw new PasswordChangeException("newPassword", "La nuova password deve essere diversa da quella attuale.");
		}

		user.setPasswordHash(passwordEncoder.encode(newPassword));
		user.setMustChangePassword(false);
		userRepository.save(user);
	}
}

package it.homehub.core.security;

import java.util.ArrayList;
import java.util.List;

import it.homehub.core.users.Permission;
import it.homehub.core.users.Role;
import it.homehub.core.users.User;
import it.homehub.core.users.UserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {

	private final UserRepository userRepository;

	public DatabaseUserDetailsService(UserRepository userRepository) {
		this.userRepository = userRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
		User user = userRepository.findByUsername(username)
				.orElseThrow(() -> new UsernameNotFoundException("User not found"));

		List<SimpleGrantedAuthority> authorities = new ArrayList<>();
		for (Role role : user.getRoles()) {
			authorities.add(new SimpleGrantedAuthority("ROLE_" + role.getCode()));
			for (Permission permission : role.getPermissions()) {
				authorities.add(new SimpleGrantedAuthority(permission.getCode()));
			}
		}
		if (user.isMustChangePassword()) {
			authorities.add(new SimpleGrantedAuthority(SecurityAuthorities.PASSWORD_CHANGE_REQUIRED));
		}

		return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
				.password(user.getPasswordHash())
				.authorities(authorities)
				.disabled(!user.isEnabled())
				.accountLocked(user.isAccountLocked())
				.build();
	}
}

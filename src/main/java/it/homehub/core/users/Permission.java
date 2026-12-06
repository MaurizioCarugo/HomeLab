package it.homehub.core.users;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "permissions")
public class Permission {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 80, unique = true)
	private String code;

	@Column(name = "module_key", length = 64)
	private String moduleKey;

	@Column(length = 255)
	private String description;

	protected Permission() {
	}

	public String getCode() {
		return code;
	}
}

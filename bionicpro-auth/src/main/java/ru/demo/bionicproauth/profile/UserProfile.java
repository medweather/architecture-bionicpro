package ru.demo.bionicproauth.profile;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Profile received from the external identity provider (Yandex ID) through
 * Keycloak Identity Brokering. The row exists only after the user has given
 * explicit consent to use the profile data.
 */
@Entity
@Table(name = "user_profile")
public class UserProfile {

	@Id
	@Column(name = "subject", nullable = false, length = 255)
	private String subject;

	@Column(name = "provider", nullable = false, length = 64)
	private String provider;

	@Column(name = "username", length = 255)
	private String username;

	@Column(name = "email", length = 320)
	private String email;

	@Column(name = "first_name", length = 255)
	private String firstName;

	@Column(name = "last_name", length = 255)
	private String lastName;

	@Column(name = "display_name", length = 255)
	private String displayName;

	@Column(name = "avatar_url", length = 1024)
	private String avatarUrl;

	@Column(name = "raw_profile", columnDefinition = "text")
	private String rawProfile;

	@Column(name = "consent_given_at", nullable = false)
	private Instant consentGivenAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	public String getSubject() {
		return subject;
	}

	public void setSubject(String subject) {
		this.subject = subject;
	}

	public String getProvider() {
		return provider;
	}

	public void setProvider(String provider) {
		this.provider = provider;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getFirstName() {
		return firstName;
	}

	public void setFirstName(String firstName) {
		this.firstName = firstName;
	}

	public String getLastName() {
		return lastName;
	}

	public void setLastName(String lastName) {
		this.lastName = lastName;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public String getAvatarUrl() {
		return avatarUrl;
	}

	public void setAvatarUrl(String avatarUrl) {
		this.avatarUrl = avatarUrl;
	}

	public String getRawProfile() {
		return rawProfile;
	}

	public void setRawProfile(String rawProfile) {
		this.rawProfile = rawProfile;
	}

	public Instant getConsentGivenAt() {
		return consentGivenAt;
	}

	public void setConsentGivenAt(Instant consentGivenAt) {
		this.consentGivenAt = consentGivenAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(Instant updatedAt) {
		this.updatedAt = updatedAt;
	}
}

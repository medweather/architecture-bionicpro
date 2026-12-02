package ru.demo.bionicproauth.profile;

import java.time.Instant;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.demo.bionicproauth.auth.AuthSession;
import ru.demo.bionicproauth.auth.TokenService;

@Service
public class ProfileService {

	private final UserProfileRepository profiles;
	private final TokenService tokens;

	public ProfileService(UserProfileRepository profiles, TokenService tokens) {
		this.profiles = profiles;
		this.tokens = tokens;
	}

	public ProfileStatus status(String subject) {
		return profiles.findById(subject)
				.filter(profile -> profile.getConsentGivenAt() != null)
				.map(profile -> new ProfileStatus(false, toResponse(profile)))
				.orElseGet(() -> new ProfileStatus(true, null));
	}

	@Transactional
	public ProfileResponse giveConsent(AuthSession session) {
		Map<String, Object> info = tokens.userInfo(session.accessToken());
		Instant now = Instant.now();

		UserProfile profile = profiles.findById(session.subject()).orElseGet(UserProfile::new);
		profile.setSubject(session.subject());
		profile.setProvider(firstNonBlank(string(info, "identity_provider"), "keycloak"));
		profile.setUsername(firstNonBlank(string(info, "preferred_username"), session.username()));
		profile.setEmail(string(info, "email"));
		profile.setFirstName(string(info, "given_name"));
		profile.setLastName(string(info, "family_name"));
		profile.setDisplayName(firstNonBlank(
				string(info, "name"),
				joinNames(string(info, "given_name"), string(info, "family_name")),
				session.username()));
		profile.setAvatarUrl(string(info, "picture"));
		profile.setRawProfile(String.valueOf(info));
		profile.setConsentGivenAt(now);
		profile.setUpdatedAt(now);
		if (profile.getCreatedAt() == null) {
			profile.setCreatedAt(now);
		}

		return toResponse(profiles.save(profile));
	}

	private ProfileResponse toResponse(UserProfile profile) {
		return new ProfileResponse(
				profile.getSubject(),
				profile.getUsername(),
				profile.getEmail(),
				profile.getFirstName(),
				profile.getLastName(),
				profile.getDisplayName(),
				profile.getAvatarUrl(),
				profile.getConsentGivenAt());
	}

	private static String string(Map<String, Object> info, String key) {
		Object value = info.get(key);
		return value == null ? null : value.toString();
	}

	private static String joinNames(String firstName, String lastName) {
		StringBuilder name = new StringBuilder();
		if (firstName != null && !firstName.isBlank()) {
			name.append(firstName.trim());
		}
		if (lastName != null && !lastName.isBlank()) {
			if (!name.isEmpty()) {
				name.append(' ');
			}
			name.append(lastName.trim());
		}
		return name.isEmpty() ? null : name.toString();
	}

	private static String firstNonBlank(String... values) {
		for (String value : values) {
			if (value != null && !value.isBlank()) {
				return value;
			}
		}
		return null;
	}
}

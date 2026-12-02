package ru.demo.bionicproauth.profile;

import java.time.Instant;

public record ProfileResponse(
		String subject,
		String username,
		String email,
		String firstName,
		String lastName,
		String displayName,
		String avatarUrl,
		Instant consentGivenAt
) {
}

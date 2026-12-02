package ru.demo.bionicproauth.auth;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Server-side authenticated session. Tokens exist only in this object and in
 * the encrypted Redis representation; they are never sent to the browser.
 */
public record AuthSession(
		String id,
		String subject,
		String username,
		List<String> roles,
		String accessToken,
		String refreshToken,
		Instant accessExpiresAt,
		Instant refreshExpiresAt,
		Instant createdAt,
		Instant lastAccessAt
) {

	public AuthSession {
		Objects.requireNonNull(id, "id");
		Objects.requireNonNull(subject, "subject");
		Objects.requireNonNull(username, "username");
		roles = List.copyOf(roles);
		Objects.requireNonNull(accessToken, "accessToken");
		Objects.requireNonNull(refreshToken, "refreshToken");
		Objects.requireNonNull(accessExpiresAt, "accessExpiresAt");
		Objects.requireNonNull(refreshExpiresAt, "refreshExpiresAt");
		Objects.requireNonNull(createdAt, "createdAt");
		Objects.requireNonNull(lastAccessAt, "lastAccessAt");
	}

	public AuthSession withId(String newId) {
		return new AuthSession(newId, subject, username, roles, accessToken, refreshToken,
				accessExpiresAt, refreshExpiresAt, createdAt, lastAccessAt);
	}

	public AuthSession withTokens(String newAccessToken, String newRefreshToken,
			Instant newAccessExpiresAt, Instant newRefreshExpiresAt) {
		return new AuthSession(id, subject, username, roles, newAccessToken, newRefreshToken,
				newAccessExpiresAt, newRefreshExpiresAt, createdAt, lastAccessAt);
	}

	public AuthSession touched(Instant now) {
		return new AuthSession(id, subject, username, roles, accessToken, refreshToken,
				accessExpiresAt, refreshExpiresAt, createdAt, now);
	}

	public boolean accessExpiresWithin(Instant now, java.time.Duration skew) {
		return !accessExpiresAt.isAfter(now.plus(skew));
	}
}

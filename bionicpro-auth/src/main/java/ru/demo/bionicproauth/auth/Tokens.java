package ru.demo.bionicproauth.auth;

import java.time.Instant;

public record Tokens(
		String accessToken,
		String refreshToken,
		String idToken,
		Instant accessExpiresAt,
		Instant refreshExpiresAt
) {
}

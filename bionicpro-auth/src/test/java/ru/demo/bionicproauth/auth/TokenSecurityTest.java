package ru.demo.bionicproauth.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import ru.demo.bionicproauth.config.SessionProperties;

class TokenSecurityTest {

	private static final String KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

	@Test
	void pkceS256MatchesRfc7636Example() {
		String verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";
		assertThat(Pkce.challenge(verifier))
				.isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");
	}

	@Test
	void tokensAreEncryptedAndDecrypted() {
		TokenCipher cipher = new TokenCipher(properties());
		String encrypted = cipher.encrypt("access-token-value");

		assertThat(encrypted).isNotEqualTo("access-token-value");
		assertThat(cipher.decrypt(encrypted)).isEqualTo("access-token-value");
	}

	@Test
	void tamperedCiphertextIsRejected() {
		TokenCipher cipher = new TokenCipher(properties());
		String encrypted = cipher.encrypt("refresh-token-value");
		char last = encrypted.charAt(encrypted.length() - 1);
		String tampered = encrypted.substring(0, encrypted.length() - 1) + (last == 'A' ? 'B' : 'A');

		assertThatThrownBy(() -> cipher.decrypt(tampered))
				.isInstanceOf(IllegalStateException.class);
	}

	private static SessionProperties properties() {
		return new SessionProperties("BIONICPRO_SESSION", true, "Lax",
				Duration.ofMinutes(30), Duration.ofHours(8), Duration.ofSeconds(30), KEY);
	}
}

package ru.demo.bionicproauth.auth;

import java.security.SecureRandom;
import java.util.Base64;

public final class RandomIds {

	private static final SecureRandom RANDOM = new SecureRandom();

	private RandomIds() {
	}

	public static String sessionId() {
		return random(32);
	}

	public static String state() {
		return random(24);
	}

	private static String random(int bytes) {
		byte[] value = new byte[bytes];
		RANDOM.nextBytes(value);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
	}
}

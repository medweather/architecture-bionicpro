package ru.demo.bionicproauth.auth;

import java.time.Duration;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class LoginStateStore {

	private static final String PREFIX = "bionicpro:login:";
	private static final Duration TTL = Duration.ofMinutes(5);

	private final StringRedisTemplate redis;

	public LoginStateStore(StringRedisTemplate redis) {
		this.redis = redis;
	}

	public record LoginState(String verifier, String nonce, String redirectAfter) {
	}

	public void save(String state, LoginState loginState) {
		String value = loginState.verifier() + "\n" + loginState.nonce() + "\n" + loginState.redirectAfter();
		redis.opsForValue().set(PREFIX + state, value, TTL);
	}

	public LoginState consume(String state) {
		String value = redis.opsForValue().getAndDelete(PREFIX + state);
		if (value == null) {
			return null;
		}
		String[] parts = value.split("\n", 3);
		if (parts.length < 2) {
			return null;
		}
		String redirectAfter = parts.length == 3 && !parts[2].isBlank() ? parts[2] : "/";
		return new LoginState(parts[0], parts[1], redirectAfter);
	}
}

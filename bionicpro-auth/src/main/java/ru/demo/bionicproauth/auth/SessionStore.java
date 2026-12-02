package ru.demo.bionicproauth.auth;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import ru.demo.bionicproauth.config.SessionProperties;

/**
 * Redis-backed session store. Access and refresh tokens are encrypted with
 * AES-GCM before they are written. Session IDs are rotated on protected
 * requests; a short-lived alias keeps concurrent requests working.
 */
@Component
public class SessionStore {

	private static final String SESSION_PREFIX = "bionicpro:session:";
	private static final String ALIAS_PREFIX = "bionicpro:session-alias:";

	private final StringRedisTemplate redis;
	private final TokenCipher cipher;
	private final SessionProperties properties;

	public SessionStore(StringRedisTemplate redis, TokenCipher cipher, SessionProperties properties) {
		this.redis = redis;
		this.cipher = cipher;
		this.properties = properties;
	}

	public record Resolved(AuthSession session, boolean fromAlias) {
	}

	public void save(AuthSession session) {
		String key = sessionKey(session.id());
		Map<String, String> values = new HashMap<>();
		values.put("subject", session.subject());
		values.put("username", session.username());
		values.put("roles", String.join(",", session.roles()));
		values.put("access_token", cipher.encrypt(session.accessToken()));
		values.put("refresh_token", cipher.encrypt(session.refreshToken()));
		values.put("access_expires_at", Long.toString(session.accessExpiresAt().toEpochMilli()));
		values.put("refresh_expires_at", Long.toString(session.refreshExpiresAt().toEpochMilli()));
		values.put("created_at", Long.toString(session.createdAt().toEpochMilli()));
		values.put("last_access_at", Long.toString(session.lastAccessAt().toEpochMilli()));

		HashOperations<String, String, String> hash = redis.opsForHash();
		hash.putAll(key, values);
		redis.expire(key, properties.ttl());
	}

	public Resolved resolve(String sessionId) {
		HashOperations<String, String, String> hash = redis.opsForHash();
		Map<String, String> values = hash.entries(sessionKey(sessionId));
		if (!values.isEmpty()) {
			return new Resolved(toSession(sessionId, values), false);
		}

		String alias = redis.opsForValue().get(aliasKey(sessionId));
		if (alias == null) {
			return null;
		}
		Map<String, String> aliasedValues = hash.entries(sessionKey(alias));
		if (aliasedValues.isEmpty()) {
			return null;
		}
		return new Resolved(toSession(alias, aliasedValues), true);
	}

	/**
	 * Atomically moves the session hash to a new ID. The old ID is kept as a
	 * short-lived alias so parallel requests carrying the previous cookie do
	 * not fail during rotation.
	 */
	public String rotate(String sessionId) {
		String oldKey = sessionKey(sessionId);
		if (!Boolean.TRUE.equals(redis.hasKey(oldKey))) {
			return redis.opsForValue().get(aliasKey(sessionId));
		}

		String newId = RandomIds.sessionId();
		try {
			redis.rename(oldKey, sessionKey(newId));
		} catch (RuntimeException exception) {
			String alias = redis.opsForValue().get(aliasKey(sessionId));
			if (alias != null) {
				return alias;
			}
			throw exception;
		}
		redis.expire(sessionKey(newId), properties.ttl());
		redis.opsForValue().set(aliasKey(sessionId), newId, properties.rotationGrace());
		return newId;
	}

	public void delete(String sessionId) {
		redis.delete(sessionKey(sessionId));
	}

	private AuthSession toSession(String id, Map<String, String> values) {
		String rolesValue = values.getOrDefault("roles", "");
		List<String> roles = Arrays.stream(rolesValue.split(","))
				.map(String::trim)
				.filter(role -> !role.isEmpty())
				.toList();

		return new AuthSession(
				id,
				required(values, "subject"),
				required(values, "username"),
				roles,
				cipher.decrypt(required(values, "access_token")),
				cipher.decrypt(required(values, "refresh_token")),
				Instant.ofEpochMilli(Long.parseLong(required(values, "access_expires_at"))),
				Instant.ofEpochMilli(Long.parseLong(required(values, "refresh_expires_at"))),
				Instant.ofEpochMilli(Long.parseLong(required(values, "created_at"))),
				Instant.ofEpochMilli(Long.parseLong(required(values, "last_access_at")))
		);
	}

	private static String required(Map<String, String> values, String key) {
		String value = values.get(key);
		if (value == null) {
			throw new IllegalStateException("Session is missing field: " + key);
		}
		return value;
	}

	private static String sessionKey(String sessionId) {
		return SESSION_PREFIX + sessionId;
	}

	private static String aliasKey(String sessionId) {
		return ALIAS_PREFIX + sessionId;
	}
}

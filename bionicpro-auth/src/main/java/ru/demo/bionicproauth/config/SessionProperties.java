package ru.demo.bionicproauth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.session")
public record SessionProperties(
		String cookieName,
		boolean cookieSecure,
		String cookieSameSite,
		Duration ttl,
		Duration maxLifetime,
		Duration rotationGrace,
		String encryptionKey
) {
}

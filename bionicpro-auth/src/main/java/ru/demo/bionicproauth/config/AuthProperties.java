package ru.demo.bionicproauth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(
		String clientId,
		String clientSecret,
		String authorizationUri,
		String tokenUri,
		String jwksUri,
		String revokeUri,
		String logoutUri,
		String redirectUri,
		String scopes,
		String userInfoUri
) {
}

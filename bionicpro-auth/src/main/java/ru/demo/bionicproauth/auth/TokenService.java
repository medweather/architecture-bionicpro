package ru.demo.bionicproauth.auth;

import java.time.Instant;
import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import ru.demo.bionicproauth.config.AuthProperties;
import ru.demo.bionicproauth.config.SessionProperties;

@Service
public class TokenService {

	private final RestClient restClient;
	private final AuthProperties authProperties;
	private final SessionProperties sessionProperties;
	private final JwtDecoder jwtDecoder;

	public TokenService(RestClient restClient, AuthProperties authProperties,
			SessionProperties sessionProperties, JwtDecoder jwtDecoder) {
		this.restClient = restClient;
		this.authProperties = authProperties;
		this.sessionProperties = sessionProperties;
		this.jwtDecoder = jwtDecoder;
	}

	public Tokens exchangeCode(String code, String codeVerifier) {
		MultiValueMap<String, String> form = baseForm();
		form.add("grant_type", "authorization_code");
		form.add("code", code);
		form.add("redirect_uri", authProperties.redirectUri());
		form.add("code_verifier", codeVerifier);
		Tokens tokens = request(form);
		if (tokens.refreshToken() == null) {
			throw new AuthException("Keycloak did not return a refresh token");
		}
		return tokens;
	}

	public Tokens refresh(String refreshToken) {
		MultiValueMap<String, String> form = baseForm();
		form.add("grant_type", "refresh_token");
		form.add("refresh_token", refreshToken);
		Tokens refreshed = request(form);
		if (refreshed.refreshToken() == null) {
			return new Tokens(refreshed.accessToken(), refreshToken, refreshed.idToken(),
					refreshed.accessExpiresAt(), refreshed.refreshExpiresAt());
		}
		return refreshed;
	}

	public Jwt decode(String accessToken) {
		return jwtDecoder.decode(accessToken);
	}

	public Map<String, Object> userInfo(String accessToken) {
		try {
			Map<String, Object> body = restClient.get()
					.uri(authProperties.userInfoUri())
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
					.retrieve()
					.body(new ParameterizedTypeReference<Map<String, Object>>() {
					});
			if (body == null) {
				throw new AuthException("Empty userinfo response");
			}
			return body;
		} catch (RestClientResponseException exception) {
			throw new AuthException("Userinfo endpoint rejected the request", exception);
		} catch (RestClientException exception) {
			throw new AuthException("Userinfo endpoint is unavailable", exception);
		}
	}

	public void revoke(String refreshToken) {
		if (refreshToken == null) {
			return;
		}
		MultiValueMap<String, String> form = baseForm();
		form.add("token", refreshToken);
		form.add("token_type_hint", "refresh_token");
		try {
			restClient.post()
					.uri(authProperties.revokeUri())
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.body(form)
					.retrieve()
					.toBodilessEntity();
		} catch (RestClientException ignored) {
			// Local logout must still succeed if Keycloak is unavailable.
		}
	}

	private MultiValueMap<String, String> baseForm() {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("client_id", authProperties.clientId());
		form.add("client_secret", authProperties.clientSecret());
		return form;
	}

	private Tokens request(MultiValueMap<String, String> form) {
		try {
			Map<String, Object> body = restClient.post()
					.uri(authProperties.tokenUri())
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.body(form)
					.retrieve()
					.body(new ParameterizedTypeReference<Map<String, Object>>() {
					});

			if (body == null) {
				throw new AuthException("Empty token response");
			}

			String accessToken = string(body, "access_token");
			String refreshToken = string(body, "refresh_token");
			String idToken = string(body, "id_token");
			if (accessToken == null) {
				throw new AuthException("Token response does not contain access_token");
			}

			Instant now = Instant.now();
			long accessSeconds = number(body, "expires_in", 120);
			long refreshSeconds = number(body, "refresh_expires_in",
					sessionProperties.maxLifetime().toSeconds());
			if (refreshSeconds <= 0) {
				refreshSeconds = sessionProperties.maxLifetime().toSeconds();
			}

			return new Tokens(accessToken, refreshToken, idToken,
					now.plusSeconds(accessSeconds), now.plusSeconds(refreshSeconds));
		} catch (RestClientResponseException exception) {
			throw new AuthException("Token endpoint rejected the request", exception);
		} catch (RestClientException exception) {
			throw new AuthException("Token endpoint is unavailable", exception);
		}
	}

	private static String string(Map<String, Object> body, String key) {
		Object value = body.get(key);
		return value == null ? null : value.toString();
	}

	private static long number(Map<String, Object> body, String key, long fallback) {
		Object value = body.get(key);
		if (value instanceof Number number) {
			return number.longValue();
		}
		if (value instanceof String text) {
			try {
				return Long.parseLong(text);
			} catch (NumberFormatException ignored) {
				return fallback;
			}
		}
		return fallback;
	}
}

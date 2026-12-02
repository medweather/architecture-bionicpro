package ru.demo.bionicproauth.auth;

import java.io.IOException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import ru.demo.bionicproauth.config.AuthProperties;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthProperties authProperties;
	private final LoginStateStore loginStates;
	private final SessionStore sessions;
	private final TokenService tokens;
	private final SessionCookieService cookies;

	public AuthController(AuthProperties authProperties, LoginStateStore loginStates,
			SessionStore sessions, TokenService tokens, SessionCookieService cookies) {
		this.authProperties = authProperties;
		this.loginStates = loginStates;
		this.sessions = sessions;
		this.tokens = tokens;
		this.cookies = cookies;
	}

	@GetMapping("/login")
	public void login(@RequestParam(required = false) String idp, HttpServletResponse response) throws IOException {
		String state = RandomIds.state();
		String nonce = RandomIds.state();
		String codeVerifier = Pkce.verifier();
		loginStates.save(state, new LoginStateStore.LoginState(codeVerifier, nonce, "/"));

		UriComponentsBuilder authorizationUri = UriComponentsBuilder.fromUriString(authProperties.authorizationUri())
				.queryParam("response_type", "code")
				.queryParam("client_id", authProperties.clientId())
				.queryParam("redirect_uri", authProperties.redirectUri())
				.queryParam("scope", authProperties.scopes())
				.queryParam("state", state)
				.queryParam("nonce", nonce)
				.queryParam("code_challenge", Pkce.challenge(codeVerifier))
				.queryParam("code_challenge_method", "S256");

		if (idp != null && !idp.isBlank()) {
			authorizationUri.queryParam("kc_idp_hint", idp);
		}

		response.sendRedirect(authorizationUri.build().encode().toUriString());
	}

	@GetMapping("/callback")
	public void callback(@RequestParam(required = false) String code,
			@RequestParam(required = false) String state,
			HttpServletResponse response) throws IOException {

		if (code == null || state == null) {
			response.sendRedirect("/?auth_error=invalid_callback");
			return;
		}

		LoginStateStore.LoginState loginState = loginStates.consume(state);
		if (loginState == null) {
			response.sendRedirect("/?auth_error=invalid_state");
			return;
		}

		try {
			Tokens tokensResult = tokens.exchangeCode(code, loginState.verifier());
			if (tokensResult.idToken() == null) {
				throw new AuthException("Keycloak did not return an ID token");
			}
			Jwt idToken = tokens.decode(tokensResult.idToken());
			if (!authProperties.clientId().equals(idToken.getClaimAsString("azp"))
					&& !idToken.getAudience().contains(authProperties.clientId())) {
				throw new AuthException("ID token audience does not match the client");
			}
			if (!loginState.nonce().equals(idToken.getClaimAsString("nonce"))) {
				throw new AuthException("ID token nonce does not match the login request");
			}

			Jwt jwt = tokens.decode(tokensResult.accessToken());
			Instant now = Instant.now();

			AuthSession session = new AuthSession(
					RandomIds.sessionId(),
					jwt.getSubject(),
					username(jwt),
					roles(jwt),
					tokensResult.accessToken(),
					tokensResult.refreshToken(),
					tokensResult.accessExpiresAt(),
					tokensResult.refreshExpiresAt(),
					now,
					now
			);

			sessions.save(session);
			cookies.write(response, session.id());
			response.sendRedirect(safeRedirect(loginState.redirectAfter()));
		} catch (RuntimeException exception) {
			response.sendRedirect("/?auth_error=login_failed");
		}
	}

	@GetMapping("/me")
	public MeResponse me(
			@RequestAttribute(SessionAuthenticationFilter.SESSION_ATTRIBUTE) AuthSession session) {
		return new MeResponse(session.subject(), session.username(), session.roles());
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(
			@RequestAttribute(SessionAuthenticationFilter.SESSION_ATTRIBUTE) AuthSession session,
			HttpServletResponse response) {
		tokens.revoke(session.refreshToken());
		sessions.delete(session.id());
		cookies.clear(response);
		return ResponseEntity.noContent().build();
	}

	private static String username(Jwt jwt) {
		String username = jwt.getClaimAsString("preferred_username");
		if (username == null) {
			username = jwt.getClaimAsString("email");
		}
		return username != null ? username : jwt.getSubject();
	}

	private static List<String> roles(Jwt jwt) {
		Object realmAccess = jwt.getClaim("realm_access");
		if (realmAccess instanceof Map<?, ?> map) {
			Object realmRoles = map.get("roles");
			if (realmRoles instanceof Collection<?> collection) {
				return collection.stream().map(Object::toString).toList();
			}
		}
		return List.of();
	}

	private static String safeRedirect(String target) {
		if (target == null || target.isBlank()) {
			return "/";
		}
		if (!target.startsWith("/") || target.startsWith("//")) {
			return "/";
		}
		return target;
	}

	public record MeResponse(String subject, String username, List<String> roles) {
	}
}

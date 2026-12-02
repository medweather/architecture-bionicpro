package ru.demo.bionicproauth.auth;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import ru.demo.bionicproauth.config.SessionProperties;

public class SessionAuthenticationFilter extends OncePerRequestFilter {

	public static final String SESSION_ATTRIBUTE = "authSession";
	public static final String ROTATED_SESSION_HEADER = "X-Session-Id";

	private static final Duration ACCESS_REFRESH_SKEW = Duration.ofSeconds(15);

	private final SessionStore sessions;
	private final TokenService tokens;
	private final SessionCookieService cookies;
	private final SessionProperties properties;

	public SessionAuthenticationFilter(SessionStore sessions, TokenService tokens,
			SessionCookieService cookies, SessionProperties properties) {
		this.sessions = sessions;
		this.tokens = tokens;
		this.cookies = cookies;
		this.properties = properties;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI();
		return path.startsWith("/api/auth/login")
				|| path.startsWith("/api/auth/callback")
				|| path.startsWith("/actuator")
				|| path.equals("/error");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {

		String cookieSessionId = cookies.read(request);
		if (cookieSessionId == null) {
			JsonErrors.unauthorized(response, "Authentication required");
			return;
		}

		SessionStore.Resolved resolved = sessions.resolve(cookieSessionId);
		if (resolved == null) {
			cookies.clear(response);
			JsonErrors.unauthorized(response, "Session not found");
			return;
		}

		AuthSession session = resolved.session();
		Instant now = Instant.now();
		if (session.createdAt().plus(properties.maxLifetime()).isBefore(now)
				|| session.refreshExpiresAt().isBefore(now)) {
			sessions.delete(session.id());
			cookies.clear(response);
			JsonErrors.unauthorized(response, "Session lifetime exceeded");
			return;
		}

		try {
			if (session.accessExpiresWithin(now, ACCESS_REFRESH_SKEW)) {
				Tokens refreshed = tokens.refresh(session.refreshToken());
				session = session.withTokens(refreshed.accessToken(), refreshed.refreshToken(),
						refreshed.accessExpiresAt(), refreshed.refreshExpiresAt());
			}

			boolean logout = request.getRequestURI().startsWith("/api/auth/logout");
			if (!logout) {
				if (!resolved.fromAlias()) {
					String newSessionId = sessions.rotate(session.id());
					if (newSessionId == null) {
						cookies.clear(response);
						JsonErrors.unauthorized(response, "Session rotated by another request");
						return;
					}
					session = session.withId(newSessionId);
				}
				session = session.touched(now);
				sessions.save(session);
				cookies.write(response, session.id());
				response.setHeader(ROTATED_SESSION_HEADER, session.id());
			}

			request.setAttribute(SESSION_ATTRIBUTE, session);
			authenticate(session);
			response.setHeader("Cache-Control", "no-store");
			response.setHeader("Pragma", "no-cache");
			filterChain.doFilter(request, response);
		} catch (AuthException exception) {
			sessions.delete(session.id());
			cookies.clear(response);
			JsonErrors.unauthorized(response, "Session expired");
		} finally {
			SecurityContextHolder.clearContext();
		}
	}

	private void authenticate(AuthSession session) {
		List<GrantedAuthority> authorities = session.roles().stream()
				.map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
				.toList();
		UsernamePasswordAuthenticationToken authentication =
				new UsernamePasswordAuthenticationToken(session.username(), null, authorities);
		authentication.setDetails(session);
		SecurityContextHolder.getContext().setAuthentication(authentication);
	}
}

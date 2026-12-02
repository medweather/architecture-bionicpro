package ru.demo.bionicproauth.auth;

import java.time.Duration;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import ru.demo.bionicproauth.config.SessionProperties;

@Component
public class SessionCookieService {

	private final SessionProperties properties;

	public SessionCookieService(SessionProperties properties) {
		this.properties = properties;
	}

	public String read(HttpServletRequest request) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return null;
		}
		for (Cookie cookie : cookies) {
			if (properties.cookieName().equals(cookie.getName())) {
				return cookie.getValue();
			}
		}
		return null;
	}

	public void write(HttpServletResponse response, String sessionId) {
		response.addHeader(HttpHeaders.SET_COOKIE, create(sessionId).toString());
	}

	public void clear(HttpServletResponse response) {
		response.addHeader(HttpHeaders.SET_COOKIE, clearCookie().toString());
	}

	private ResponseCookie create(String sessionId) {
		return base(sessionId).maxAge(properties.ttl()).build();
	}

	private ResponseCookie clearCookie() {
		return base("").maxAge(Duration.ZERO).build();
	}

	private ResponseCookie.ResponseCookieBuilder base(String value) {
		return ResponseCookie.from(properties.cookieName(), value)
				.httpOnly(true)
				.secure(properties.cookieSecure())
				.sameSite(properties.cookieSameSite())
				.path("/");
	}
}

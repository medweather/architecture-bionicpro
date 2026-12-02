package ru.demo.bionicproauth.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.client.RestClient;

import ru.demo.bionicproauth.config.AuthProperties;
import ru.demo.bionicproauth.config.SessionProperties;

class TokenServiceTest {

	private HttpServer server;
	private TokenService tokenService;
	private final AtomicReference<String> lastRequestBody = new AtomicReference<>();

	@BeforeEach
	void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		server.createContext("/token", exchange -> {
			lastRequestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] response = """
					{"access_token":"access","refresh_token":"refresh","id_token":"id",
					 "expires_in":120,"refresh_expires_in":1800}
					""".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		server.start();

		String tokenUri = "http://localhost:" + server.getAddress().getPort() + "/token";
		AuthProperties auth = new AuthProperties(
				"bionicpro-auth", "secret",
				"http://localhost/authorize", tokenUri,
				"http://localhost/certs", "http://localhost/revoke",
				"http://localhost/logout",
				"http://localhost/callback", "openid profile email",
				"http://localhost/userinfo");
		SessionProperties session = new SessionProperties(
				"BIONICPRO_SESSION", false, "Lax",
				Duration.ofMinutes(30), Duration.ofHours(8), Duration.ofSeconds(30),
				"MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
		JwtDecoder unusedDecoder = token -> {
			throw new UnsupportedOperationException("not used in this test");
		};

		tokenService = new TokenService(RestClient.create(), auth, session, unusedDecoder);
	}

	@AfterEach
	void tearDown() {
		server.stop(0);
	}

	@Test
	void exchangesAuthorizationCodeWithPkce() {
		Tokens tokens = tokenService.exchangeCode("test-code", "test-verifier");

		assertThat(tokens.accessToken()).isEqualTo("access");
		assertThat(tokens.refreshToken()).isEqualTo("refresh");
		assertThat(tokens.idToken()).isEqualTo("id");
		assertThat(tokens.accessExpiresAt()).isAfter(java.time.Instant.now());
		assertThat(lastRequestBody.get())
				.contains("grant_type=authorization_code")
				.contains("code=test-code")
				.contains("code_verifier=test-verifier")
				.contains("client_id=bionicpro-auth");
	}

	@Test
	void refreshesWithRefreshToken() {
		Tokens tokens = tokenService.refresh("old-refresh");

		assertThat(tokens.accessToken()).isEqualTo("access");
		assertThat(tokens.refreshToken()).isEqualTo("refresh");
		assertThat(lastRequestBody.get())
				.contains("grant_type=refresh_token")
				.contains("refresh_token=old-refresh");
	}
}

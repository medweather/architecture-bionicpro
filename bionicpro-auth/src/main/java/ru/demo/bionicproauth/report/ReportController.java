package ru.demo.bionicproauth.report;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import ru.demo.bionicproauth.auth.AuthSession;
import ru.demo.bionicproauth.auth.SessionAuthenticationFilter;
import ru.demo.bionicproauth.config.ReportProperties;

@RestController
public class ReportController {

	private static final MediaType TEXT_CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

	private final ReportProperties reportProperties;
	private final RestClient restClient;

	public ReportController(ReportProperties reportProperties, RestClient restClient) {
		this.reportProperties = reportProperties;
		this.restClient = restClient;
	}

	@GetMapping("/api/reports")
	public ResponseEntity<byte[]> report(
			@RequestAttribute(SessionAuthenticationFilter.SESSION_ATTRIBUTE) AuthSession session) {

		if (StringUtils.hasText(reportProperties.apiUrl())) {
			return proxyReport(session);
		}
		return demoReport(session);
	}

	private ResponseEntity<byte[]> proxyReport(AuthSession session) {
		try {
			ResponseEntity<byte[]> upstream = restClient.get()
					.uri(reportProperties.apiUrl())
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + session.accessToken())
					.retrieve()
					.toEntity(byte[].class);

			MediaType contentType = upstream.getHeaders().getContentType();
			ResponseEntity.BodyBuilder response = ResponseEntity.status(upstream.getStatusCode())
					.contentType(contentType != null ? contentType : MediaType.APPLICATION_OCTET_STREAM);
			String disposition = upstream.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
			if (disposition != null) {
				response.header(HttpHeaders.CONTENT_DISPOSITION, disposition);
			}
			return response.body(upstream.getBody());
		} catch (RestClientResponseException exception) {
			return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
		}
	}

	private ResponseEntity<byte[]> demoReport(AuthSession session) {
		String csv = "subject,username,roles,generated_at\n"
				+ csv(session.subject()) + ","
				+ csv(session.username()) + ","
				+ csv(String.join("|", session.roles())) + ","
				+ csv(Instant.now().toString()) + "\n";

		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bionicpro-report.csv\"")
				.contentType(TEXT_CSV)
				.body(csv.getBytes(StandardCharsets.UTF_8));
	}

	private static String csv(String value) {
		return "\"" + value.replace("\"", "\"\"") + "\"";
	}
}

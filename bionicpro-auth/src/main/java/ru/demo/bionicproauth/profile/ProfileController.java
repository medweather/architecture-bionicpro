package ru.demo.bionicproauth.profile;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ru.demo.bionicproauth.auth.AuthException;
import ru.demo.bionicproauth.auth.AuthSession;
import ru.demo.bionicproauth.auth.SessionAuthenticationFilter;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

	private final ProfileService profiles;

	public ProfileController(ProfileService profiles) {
		this.profiles = profiles;
	}

	@GetMapping("/status")
	public ProfileStatus status(
			@RequestAttribute(SessionAuthenticationFilter.SESSION_ATTRIBUTE) AuthSession session) {
		return profiles.status(session.subject());
	}

	@PostMapping("/consent")
	public ResponseEntity<ProfileResponse> consent(
			@RequestAttribute(SessionAuthenticationFilter.SESSION_ATTRIBUTE) AuthSession session) {
		try {
			return ResponseEntity.ok(profiles.giveConsent(session));
		} catch (AuthException exception) {
			return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
		}
	}
}

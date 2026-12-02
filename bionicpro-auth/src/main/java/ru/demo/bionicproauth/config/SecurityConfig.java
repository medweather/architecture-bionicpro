package ru.demo.bionicproauth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

import ru.demo.bionicproauth.auth.JsonErrors;
import ru.demo.bionicproauth.auth.SessionAuthenticationFilter;
import ru.demo.bionicproauth.auth.SessionCookieService;
import ru.demo.bionicproauth.auth.SessionStore;
import ru.demo.bionicproauth.auth.TokenService;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, SessionStore sessions, TokenService tokens,
			SessionCookieService cookies, SessionProperties properties) throws Exception {
		SessionAuthenticationFilter sessionFilter =
				new SessionAuthenticationFilter(sessions, tokens, cookies, properties);
		http
				.csrf(AbstractHttpConfigurer::disable)
				.cors(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers("/api/auth/login", "/api/auth/callback", "/actuator/health", "/error")
						.permitAll()
						.requestMatchers("/api/reports").hasRole("prothetic_user")
						.anyRequest().authenticated())
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint((request, response, exception) ->
								JsonErrors.unauthorized(response, "Authentication required"))
						.accessDeniedHandler((request, response, exception) ->
								JsonErrors.forbidden(response, "Access denied")))
				.addFilterBefore(sessionFilter, AuthorizationFilter.class);
		return http.build();
	}
}

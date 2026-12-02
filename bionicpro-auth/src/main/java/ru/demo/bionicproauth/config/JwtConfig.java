package ru.demo.bionicproauth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

@Configuration
public class JwtConfig {

	@Bean
	JwtDecoder jwtDecoder(AuthProperties properties) {
		return NimbusJwtDecoder.withJwkSetUri(properties.jwksUri()).build();
	}
}

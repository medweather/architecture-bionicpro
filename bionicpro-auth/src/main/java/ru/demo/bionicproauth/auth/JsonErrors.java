package ru.demo.bionicproauth.auth;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

public final class JsonErrors {

	private JsonErrors() {
	}

	public static void unauthorized(HttpServletResponse response, String message) {
		write(response, HttpServletResponse.SC_UNAUTHORIZED, message);
	}

	public static void forbidden(HttpServletResponse response, String message) {
		write(response, HttpServletResponse.SC_FORBIDDEN, message);
	}

	private static void write(HttpServletResponse response, int status, String message) {
		if (response.isCommitted()) {
			return;
		}
		response.setStatus(status);
		response.setContentType("application/json");
		response.setCharacterEncoding("UTF-8");
		try {
			response.getWriter().write("{\"error\":\"" + escape(message) + "\"}");
		} catch (IOException exception) {
			throw new IllegalStateException("Unable to write error response", exception);
		}
	}

	private static String escape(String value) {
		return value.replace("\\", "\\\\").replace("\"", "\\\"");
	}
}

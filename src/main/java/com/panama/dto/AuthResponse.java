package com.panama.dto;

public record AuthResponse(
        boolean success,
        String message,
        String name,
        String email,
        String role
) {

    public static AuthResponse success(
            String message,
            String name,
            String email,
            String role) {

        return new AuthResponse(
                true,
                message,
                name,
                email,
                role
        );
    }

    public static AuthResponse failure(String message) {
        return new AuthResponse(
                false,
                message,
                null,
                null,
                null
        );
    }
}
package br.com.nassautickets.security;

/** Usuário autenticado, extraído do token JWT. */
public record AuthUser(String id, String name, String email, String role) {
    public static final String ATTRIBUTE = "currentUser";
}

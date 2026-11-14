package br.com.nassautickets.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Protege as rotas anotadas com @Auth: responde 401 sem token válido e 403 se o perfil não tiver permissão. */
@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final JwtService jwt;

    public AuthInterceptor(JwtService jwt) {
        this.jwt = jwt;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        Auth auth = method.getMethodAnnotation(Auth.class);
        if (auth == null) {
            return true;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            reject(response, 401, "Autenticação necessária.");
            return false;
        }

        AuthUser user;
        try {
            user = jwt.verify(header.substring(7));
        } catch (JwtException | IllegalArgumentException e) {
            reject(response, 401, "Sessão inválida ou expirada.");
            return false;
        }

        if (auth.roles().length > 0 && !Arrays.asList(auth.roles()).contains(user.role())) {
            reject(response, 403, "Perfil sem permissão para esta operação.");
            return false;
        }

        request.setAttribute(AuthUser.ATTRIBUTE, user);
        return true;
    }

    private static void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"message\":\"" + message + "\"}");
    }
}

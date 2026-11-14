package br.com.nassautickets.auth;

import br.com.nassautickets.common.ApiException;
import br.com.nassautickets.common.Rows;
import br.com.nassautickets.security.Auth;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Gestão de usuários atendentes. Só o perfil ATENDENTE acessa. */
@RestController
@RequestMapping("/api/users")
public class UserController {
    private final JdbcTemplate jdbc;
    private final BCryptPasswordEncoder passwords;

    public UserController(JdbcTemplate jdbc, BCryptPasswordEncoder passwords) {
        this.jdbc = jdbc;
        this.passwords = passwords;
    }

    public record CreateUserRequest(String name, String email, String password, String role) {
    }

    @Auth(roles = "ATENDENTE")
    @GetMapping
    public Map<String, Object> list() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("users", Rows.clean(jdbc.queryForList(
                "SELECT id,name,email,role,active,created_at FROM users ORDER BY name")));
        return response;
    }

    @Auth(roles = "ATENDENTE")
    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@RequestBody CreateUserRequest body) {
        String role = body.role() == null ? "ATENDENTE" : body.role();
        if (body.name() == null || body.name().isBlank() || body.email() == null || body.email().isBlank()
                || body.password() == null || !"ATENDENTE".equals(role)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Dados de usuário inválidos.");
        }
        if (body.password().length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A senha deve ter pelo menos 8 caracteres.");
        }
        String id = UUID.randomUUID().toString();
        String name = body.name().trim();
        String email = body.email().trim().toLowerCase();
        try {
            jdbc.update("INSERT INTO users(id,name,email,password_hash,role) VALUES(?,?,?,?,?)",
                    id, name, email, passwords.encode(body.password()), role);
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "Este e-mail já está cadastrado.");
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", id);
        response.put("name", name);
        response.put("email", email);
        response.put("role", role);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}

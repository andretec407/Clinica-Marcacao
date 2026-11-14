package br.com.nassautickets.auth;

import br.com.nassautickets.common.ApiException;
import br.com.nassautickets.common.Cpf;
import br.com.nassautickets.security.JwtService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Cadastro de paciente e login. Rotas públicas. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final ZoneId RECIFE = ZoneId.of("America/Recife");

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final BCryptPasswordEncoder passwords;
    private final JwtService jwt;

    public AuthController(JdbcTemplate jdbc, TransactionTemplate tx, BCryptPasswordEncoder passwords, JwtService jwt) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.passwords = passwords;
        this.jwt = jwt;
    }

    public record RegisterRequest(String fullName, String cpf, String birthDate, String email, String phone,
            String password, String paymentType) {
    }

    public record LoginRequest(String email, String password) {
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterRequest body) {
        if (isBlank(body.fullName()) || isBlank(body.cpf()) || isBlank(body.birthDate())
                || isBlank(body.email()) || isBlank(body.phone()) || isBlank(body.password())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Preencha todos os campos obrigatórios.");
        }
        if (body.password().length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A senha deve ter pelo menos 8 caracteres.");
        }
        String paymentType = body.paymentType() == null ? "PARTICULAR" : body.paymentType();
        if (!List.of("PARTICULAR", "CONVENIO").contains(paymentType)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Tipo de pagamento inválido.");
        }

        String name = body.fullName().trim();
        String email = body.email().trim().toLowerCase();
        String phone = body.phone().trim();
        String cpf = Cpf.normalize(body.cpf());
        if (name.length() > 120 || email.length() > 180 || phone.length() > 25) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Um ou mais campos excedem o tamanho permitido.");
        }
        if (!Cpf.isValid(cpf)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Informe um CPF válido com 11 dígitos.");
        }
        LocalDate birth;
        try {
            birth = LocalDate.parse(body.birthDate().trim());
        } catch (DateTimeParseException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Informe uma data de nascimento válida.");
        }
        if (birth.isAfter(LocalDate.now(RECIFE))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Informe uma data de nascimento válida.");
        }

        if (!jdbc.queryForList("SELECT id FROM users WHERE email=? LIMIT 1", email).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Este e-mail já está cadastrado.");
        }
        if (!jdbc.queryForList("SELECT id FROM patients WHERE cpf=? LIMIT 1", cpf).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Este CPF já está cadastrado.");
        }

        String userId = UUID.randomUUID().toString();
        String hash = passwords.encode(body.password());
        try {
            tx.executeWithoutResult(ts -> {
                jdbc.update("INSERT INTO users(id,name,email,password_hash,role) VALUES(?,?,?,?,'PACIENTE')",
                        userId, name, email, hash);
                jdbc.update("INSERT INTO patients(id,user_id,full_name,cpf,birth_date,email,phone,payment_type) "
                        + "VALUES(?,?,?,?,?,?,?,?)",
                        UUID.randomUUID().toString(), userId, name, cpf, birth, email, phone, paymentType);
            });
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "Este e-mail ou CPF já está cadastrado.");
        }

        Map<String, Object> response = session(userId, name, email, "PACIENTE");
        response.put("message", "Paciente cadastrado com sucesso.");
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest body) {
        if (isBlank(body.email()) || isBlank(body.password())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "E-mail e senha são obrigatórios.");
        }
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id,name,email,password_hash,role FROM users WHERE email=? AND active=1",
                body.email().trim().toLowerCase());
        if (rows.isEmpty() || !passwords.matches(body.password(), (String) rows.get(0).get("password_hash"))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas.");
        }
        Map<String, Object> user = rows.get(0);
        return session((String) user.get("id"), (String) user.get("name"), (String) user.get("email"),
                (String) user.get("role"));
    }

    private Map<String, Object> session(String id, String name, String email, String role) {
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("id", id);
        user.put("name", name);
        user.put("email", email);
        user.put("role", role);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("token", jwt.sign(id, name, email, role));
        response.put("user", user);
        return response;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

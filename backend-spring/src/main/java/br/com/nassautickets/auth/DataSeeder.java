package br.com.nassautickets.auth;

// Credenciais fictícias, apenas para demonstração e desenvolvimento.
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** Cria as contas de demonstração (SEED_DEMO_USERS=true). Use só em desenvolvimento. */
@Component
@ConditionalOnProperty(name = "nassau.seed-demo-users", havingValue = "true")
public class DataSeeder implements CommandLineRunner {
    private final JdbcTemplate jdbc;
    private final BCryptPasswordEncoder passwords;

    public DataSeeder(JdbcTemplate jdbc, BCryptPasswordEncoder passwords) {
        this.jdbc = jdbc;
        this.passwords = passwords;
    }

    @Override
    public void run(String... args) {
        createIfMissing("Atendente Demo", "atendente@demo.local", "Atendente123!", "ATENDENTE");
        createIfMissing("Paciente Demo", "paciente@demo.local", "Paciente123!", "PACIENTE");
    }

    private void createIfMissing(String name, String email, String password, String role) {
        if (!jdbc.queryForList("SELECT id FROM users WHERE email=?", email).isEmpty()) {
            return;
        }
        String id = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO users(id,name,email,password_hash,role) VALUES(?,?,?,?,?)",
                id, name, email, passwords.encode(password), role);
        if ("PACIENTE".equals(role)) {
            jdbc.update("INSERT INTO patients(id,user_id,full_name,cpf,birth_date,email,phone,payment_type) "
                    + "VALUES(?,?,?,?,?,?,?,?)",
                    UUID.randomUUID().toString(), id, name, "52998224725", LocalDate.of(1995, 1, 1), email,
                    "(81) 99999-0000", "PARTICULAR");
        }
    }
}

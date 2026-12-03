package cl.duoc.streetwear_backend.config;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import cl.duoc.streetwear_backend.models.Role;
import cl.duoc.streetwear_backend.models.User;
import cl.duoc.streetwear_backend.repositories.UserRepository;

@Component
@Profile("!demo")
public class InitialAccounts implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(InitialAccounts.class);
    private static final Pattern PREDICTABLE_PASSWORD =
            Pattern.compile("(?i)(?:caos|admin(?:istrador)?|cliente|empleado|emoleado)\\d+\\p{Punct}*");

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final List<Account> accounts;

    public InitialAccounts(UserRepository users, PasswordEncoder encoder,
            @Value("${CAOS_ADMIN_INITIAL_PASSWORD:}") String adminPassword,
            @Value("${CAOS_EMPLOYEE_INITIAL_PASSWORD:}") String employeePassword,
            @Value("${CAOS_CUSTOMER_INITIAL_PASSWORD:}") String customerPassword) {
        this.users = users;
        this.encoder = encoder;
        this.accounts = List.of(
                new Account("Administrador", "admin@caos.cl", Role.ADMIN, adminPassword),
                new Account("Empleado", "empleado@caos.cl", Role.EMPLOYEE, employeePassword),
                new Account("Cliente", "cliente@caos.cl", Role.CUSTOMER, customerPassword));
    }

    @Override
    public void run(String... args) {
        var accountsToSave = new ArrayList<User>();
        int created = 0;
        int updated = 0;

        for (Account account : accounts) {
            if (account.password().isEmpty()) {
                continue;
            }
            if (!isValidPassword(account.password())) {
                log.warn("La clave inicial de {} requiere reemplazo por una clave privada y distinta.", account.email());
                continue;
            }

            var existing = users.findByEmail(account.email());
            if (existing.isEmpty()) {
                User user = new User(account.name(), account.email(), encoder.encode(account.password()));
                user.setRole(account.role());
                accountsToSave.add(user);
                created++;
                continue;
            }

            User user = existing.get();
            if (user.getRole() != account.role()) {
                log.warn("La cuenta inicial {} ya está registrada con otro rol.", account.email());
                continue;
            }
            if (!encoder.matches(account.password(), user.getPasswordHash())) {
                user.setPasswordHash(encoder.encode(account.password()));
                accountsToSave.add(user);
                updated++;
            }
        }

        if (!accountsToSave.isEmpty()) {
            users.saveAll(accountsToSave);
            log.info("Se crearon {} cuentas iniciales y se actualizaron {} contraseñas.", created, updated);
        }
    }

    private boolean isValidPassword(String password) {
        return !password.isBlank()
                && password.length() >= 8
                && password.getBytes(StandardCharsets.UTF_8).length <= 72
                && !PREDICTABLE_PASSWORD.matcher(password).matches()
                && accounts.stream().noneMatch(account -> password.equalsIgnoreCase(account.email()))
                && accounts.stream().filter(account -> password.equals(account.password())).count() == 1;
    }

    private record Account(String name, String email, Role role, String password) {}
}

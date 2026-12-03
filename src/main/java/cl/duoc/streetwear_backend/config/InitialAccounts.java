package cl.duoc.streetwear_backend.config;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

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
        var newUsers = new ArrayList<User>();
        var passwords = new HashSet<String>();

        for (Account account : accounts) {
            if (account.password().isEmpty()) {
                continue;
            }
            if (users.existsByEmail(account.email())) {
                log.info("La cuenta inicial {} ya existe. Se conservaron sus datos y permisos.", account.email());
                continue;
            }

            validatePassword(account.password());
            if (!passwords.add(account.password())) {
                throw new IllegalArgumentException("Las cuentas iniciales requieren contraseñas distintas.");
            }

            User user = new User(account.name(), account.email(), encoder.encode(account.password()));
            user.setRole(account.role());
            newUsers.add(user);
        }

        if (!newUsers.isEmpty()) {
            users.saveAll(newUsers);
            log.info("Se crearon {} cuentas iniciales.", newUsers.size());
        }
    }

    private void validatePassword(String password) {
        if (password.isBlank() || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72
                || "CAOS2026!".equals(password)) {
            throw new IllegalArgumentException("Las cuentas iniciales requieren contraseñas privadas válidas.");
        }
    }

    private record Account(String name, String email, Role role, String password) {}
}

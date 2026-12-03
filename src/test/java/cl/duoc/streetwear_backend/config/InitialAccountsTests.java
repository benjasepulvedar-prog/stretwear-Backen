package cl.duoc.streetwear_backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import cl.duoc.streetwear_backend.models.Role;
import cl.duoc.streetwear_backend.models.User;
import cl.duoc.streetwear_backend.repositories.UserRepository;

class InitialAccountsTests {

    @Test
    void createsTheThreeRolesWithEncodedPrivatePasswords() {
        var users = mock(UserRepository.class);
        var encoder = new BCryptPasswordEncoder();
        var adminPassword = "Prueba-admin-unicamente";
        var employeePassword = "Prueba-empleado-unicamente";
        var customerPassword = "Prueba-cliente-unicamente";

        new InitialAccounts(users, encoder, adminPassword, employeePassword, customerPassword).run();

        var saved = ArgumentCaptor.<Iterable<User>>captor();
        verify(users).saveAll(saved.capture());
        assertThat(saved.getValue()).extracting(User::getEmail, User::getRole)
                .containsExactly(
                        tuple("admin@caos.cl", Role.ADMIN),
                        tuple("empleado@caos.cl", Role.EMPLOYEE),
                        tuple("cliente@caos.cl", Role.CUSTOMER));
        assertThat(saved.getValue()).satisfiesExactly(
                user -> assertThat(encoder.matches(adminPassword, user.getPasswordHash())).isTrue(),
                user -> assertThat(encoder.matches(employeePassword, user.getPasswordHash())).isTrue(),
                user -> assertThat(encoder.matches(customerPassword, user.getPasswordHash())).isTrue());
    }

    @Test
    void preservesAnAccountWithAnUnchangedPasswordOrADifferentRole() {
        var users = mock(UserRepository.class);
        var encoder = new BCryptPasswordEncoder();
        var admin = new User("Administrador original", "admin@caos.cl",
                encoder.encode("Clave-original-privada"));
        admin.setRole(Role.ADMIN);
        var customer = new User("Cuenta existente", "empleado@caos.cl",
                encoder.encode("empleado@caos.cl"));
        when(users.findByEmail("admin@caos.cl")).thenReturn(Optional.of(admin));
        when(users.findByEmail("empleado@caos.cl")).thenReturn(Optional.of(customer));

        new InitialAccounts(users, encoder, "Clave-original-privada",
                "Prueba-empleado-unicamente", "").run();

        verify(users).findByEmail("admin@caos.cl");
        verify(users).findByEmail("empleado@caos.cl");
        verifyNoMoreInteractions(users);
        assertThat(encoder.matches("Clave-original-privada", admin.getPasswordHash())).isTrue();
        assertThat(customer.getRole()).isEqualTo(Role.CUSTOMER);
    }

    @Test
    void appliesTheNewPrivatePasswordToAnExistingAccountWithTheExpectedRole() {
        var users = mock(UserRepository.class);
        var encoder = new BCryptPasswordEncoder();
        var admin = new User("Administrador original", "admin@caos.cl",
                encoder.encode("Clave-privada-previa"));
        admin.setRole(Role.ADMIN);
        when(users.findByEmail("admin@caos.cl")).thenReturn(Optional.of(admin));

        new InitialAccounts(users, encoder, "Prueba-admin-unicamente", "", "").run();

        verify(users).saveAll(List.of(admin));
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(encoder.matches("Prueba-admin-unicamente", admin.getPasswordHash())).isTrue();
    }

    @Test
    void skipsPublicDemoPasswordsEmailAddressesAndPredictableRolePasswords() {
        var users = mock(UserRepository.class);
        var encoder = mock(BCryptPasswordEncoder.class);

        new InitialAccounts(users, encoder, "CAOS2026!", "empleado@caos.cl", "cliente519032").run();

        verifyNoInteractions(users, encoder);
    }
}

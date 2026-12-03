package cl.duoc.streetwear_backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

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
    void preservesExistingAccounts() {
        var users = mock(UserRepository.class);
        var encoder = mock(BCryptPasswordEncoder.class);
        when(users.existsByEmail("admin@caos.cl")).thenReturn(true);

        new InitialAccounts(users, encoder, "Prueba-admin-unicamente", "", "").run();

        verify(users).existsByEmail("admin@caos.cl");
        verifyNoMoreInteractions(users);
        verifyNoInteractions(encoder);
    }

    @Test
    void rejectsThePublicDemoPassword() {
        var users = mock(UserRepository.class);
        var encoder = mock(BCryptPasswordEncoder.class);

        assertThatThrownBy(() -> new InitialAccounts(users, encoder, "CAOS2026!", "", "").run())
                .isInstanceOf(IllegalArgumentException.class);

        verify(users).existsByEmail("admin@caos.cl");
        verifyNoMoreInteractions(users);
        verifyNoInteractions(encoder);
    }
}

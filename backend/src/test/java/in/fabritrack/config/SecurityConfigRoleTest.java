package in.fabritrack.config;

import in.fabritrack.model.ErpUser;
import in.fabritrack.repo.ErpUserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SecurityConfigRoleTest {
    private final SecurityConfig config = new SecurityConfig();

    @Test
    void loadsEnabledDatabaseUserWithItsPersistedRole() {
        ErpUserRepository repository = mock(ErpUserRepository.class);
        ErpUser stored = new ErpUser();
        stored.username = "store";
        stored.passwordHash = "{bcrypt}encoded-password";
        stored.role = "STOREKEEPER";
        stored.enabled = true;
        when(repository.findByUsernameIgnoreCase("store")).thenReturn(Optional.of(stored));

        UserDetailsService users = config.userDetailsService(repository);
        var user = users.loadUserByUsername(" STORE ");

        assertEquals("store", user.getUsername());
        assertEquals("{bcrypt}encoded-password", user.getPassword());
        assertTrue(user.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STOREKEEPER")));
    }

    @Test
    void rejectsDisabledDatabaseUser() {
        ErpUserRepository repository = mock(ErpUserRepository.class);
        ErpUser stored = new ErpUser();
        stored.username = "former-user";
        stored.passwordHash = "{bcrypt}encoded-password";
        stored.role = "ACCOUNTANT";
        stored.enabled = false;
        when(repository.findByUsernameIgnoreCase("former-user")).thenReturn(Optional.of(stored));

        UserDetailsService users = config.userDetailsService(repository);
        assertThrows(UsernameNotFoundException.class, () -> users.loadUserByUsername("former-user"));
    }

    @Test
    void rejectsUnknownDatabaseUser() {
        ErpUserRepository repository = mock(ErpUserRepository.class);
        when(repository.findByUsernameIgnoreCase("missing")).thenReturn(Optional.empty());

        UserDetailsService users = config.userDetailsService(repository);
        assertThrows(UsernameNotFoundException.class, () -> users.loadUserByUsername("missing"));
    }
}

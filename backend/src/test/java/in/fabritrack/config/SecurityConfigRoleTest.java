package in.fabritrack.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigRoleTest {
    private final SecurityConfig config = new SecurityConfig();
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void createsConfiguredStaffAccountsWithDistinctRoles() {
        UserDetailsService users = config.userDetailsService(
            "admin", "admin-secret",
            "store", "store-secret",
            "manager", "manager-secret",
            "accounts", "accounts-secret",
            encoder
        );

        assertTrue(users.loadUserByUsername("admin").getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
        assertTrue(users.loadUserByUsername("store").getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_STOREKEEPER")));
        assertTrue(users.loadUserByUsername("manager").getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_PRODUCTION_MANAGER")));
        assertTrue(users.loadUserByUsername("accounts").getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ACCOUNTANT")));
    }

    @Test
    void keepsStaffAccountsOptionalWhenNoCredentialsAreConfigured() {
        UserDetailsService users = config.userDetailsService(
            "admin", "admin-secret", "", "", "", "", "", "", encoder
        );
        assertNotNull(users.loadUserByUsername("admin"));
        assertThrows(org.springframework.security.core.userdetails.UsernameNotFoundException.class,
            () -> users.loadUserByUsername("store"));
    }

    @Test
    void rejectsStaffAccountWithOnlyUsernameOrPassword() {
        assertThrows(IllegalStateException.class, () -> config.userDetailsService(
            "admin", "admin-secret", "store", "", "", "", "", "", encoder
        ));
    }

    @Test
    void rejectsDuplicateStaffUsernames() {
        assertThrows(IllegalStateException.class, () -> config.userDetailsService(
            "admin", "admin-secret", "admin", "store-secret", "", "", "", "", encoder
        ));
    }
    @Test
    void trimsStaffUsernamesBeforeCheckingForDuplicates() {
        assertThrows(IllegalStateException.class, () -> config.userDetailsService(
            "admin", "admin-secret", " admin ", "store-secret", "", "", "", "", encoder
        ));
    }

    @Test
    void rejectsBlankAdminUsername() {
        assertThrows(IllegalStateException.class, () -> config.userDetailsService(
            " ", "admin-secret", "", "", "", "", "", "", encoder
        ));
    }

    @Test
    void rejectsInternalWhitespaceInStaffUsername() {
        assertThrows(IllegalStateException.class, () -> config.userDetailsService(
            "admin", "admin-secret", "store keeper", "store-secret", "", "", "", "", encoder
        ));
    }

}

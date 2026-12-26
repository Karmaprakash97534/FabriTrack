package in.fabritrack.config;

import in.fabritrack.model.ErpUser;
import in.fabritrack.repo.ErpUserRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class ErpUserBootstrap implements ApplicationRunner {
    private final ErpUserRepository users;
    private final PasswordEncoder encoder;
    private final String adminUsername, adminPassword;
    private final String storekeeperUsername, storekeeperPassword;
    private final String productionManagerUsername, productionManagerPassword;
    private final String accountantUsername, accountantPassword;

    public ErpUserBootstrap(ErpUserRepository users, PasswordEncoder encoder,
            @Value("${ADMIN_USERNAME:admin}") String adminUsername,
            @Value("${ADMIN_PASSWORD:}") String adminPassword,
            @Value("${STOREKEEPER_USERNAME:}") String storekeeperUsername,
            @Value("${STOREKEEPER_PASSWORD:}") String storekeeperPassword,
            @Value("${PRODUCTION_MANAGER_USERNAME:}") String productionManagerUsername,
            @Value("${PRODUCTION_MANAGER_PASSWORD:}") String productionManagerPassword,
            @Value("${ACCOUNTANT_USERNAME:}") String accountantUsername,
            @Value("${ACCOUNTANT_PASSWORD:}") String accountantPassword) {
        this.users = users;
        this.encoder = encoder;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.storekeeperUsername = storekeeperUsername;
        this.storekeeperPassword = storekeeperPassword;
        this.productionManagerUsername = productionManagerUsername;
        this.productionManagerPassword = productionManagerPassword;
        this.accountantUsername = accountantUsername;
        this.accountantPassword = accountantPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        // Existing database accounts always win; environment credentials never overwrite them.
        if (users.count() > 0) return;
        List<ErpUser> initialUsers = new ArrayList<>();
        add(initialUsers, adminUsername, adminPassword, "ADMIN", true);
        addOptional(initialUsers, storekeeperUsername, storekeeperPassword, "STOREKEEPER");
        addOptional(initialUsers, productionManagerUsername, productionManagerPassword, "PRODUCTION_MANAGER");
        addOptional(initialUsers, accountantUsername, accountantPassword, "ACCOUNTANT");
        users.saveAll(initialUsers);
    }

    private void addOptional(List<ErpUser> target, String username, String password, String role) {
        boolean hasUsername = username != null && !username.isBlank();
        boolean hasPassword = password != null && !password.isBlank();
        if (!hasUsername && !hasPassword) return;
        if (!hasUsername || !hasPassword) {
            throw new IllegalStateException(role + " requires both username and password environment variables.");
        }
        add(target, username, password, role, false);
    }

    private void add(List<ErpUser> target, String username, String password, String role, boolean required) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            if (required) throw new IllegalStateException("ADMIN_USERNAME and ADMIN_PASSWORD must be configured.");
            throw new IllegalStateException(role + " credentials must be configured.");
        }
        String normalized = username.trim();
        if (normalized.length() > 80 || normalized.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalStateException(role + " username must be at most 80 characters with no internal whitespace.");
        }
        if (target.stream().anyMatch(user -> user.username.equalsIgnoreCase(normalized))) {
            throw new IllegalStateException("ERP login usernames must be unique.");
        }
        ErpUser user = new ErpUser();
        user.username = normalized;
        user.passwordHash = encoder.encode(password);
        user.role = role;
        target.add(user);
    }
}

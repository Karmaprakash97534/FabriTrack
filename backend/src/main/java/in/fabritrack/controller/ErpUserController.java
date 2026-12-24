package in.fabritrack.controller;

import in.fabritrack.model.ErpUser;
import in.fabritrack.repo.ErpUserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/erp/users")
public class ErpUserController {
    private static final List<String> ROLES = List.of("ADMIN", "STOREKEEPER", "PRODUCTION_MANAGER", "ACCOUNTANT");
    private final ErpUserRepository users;
    private final PasswordEncoder encoder;

    public ErpUserController(ErpUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    public record UserView(Long id, String username, String role, boolean enabled) {}
    public record CreateUserRequest(
        @NotBlank @Size(max = 80) @Pattern(regexp = "^[^\\s]+$") String username,
        @NotBlank @Size(min = 12, max = 72) String password,
        @NotBlank String role) {}
    public record UpdateUserRequest(@NotBlank String role, boolean enabled,
        @Size(min = 12, max = 72) String password) {}

    @GetMapping
    public List<UserView> listUsers() {
        return users.findAllByOrderByUsernameAsc().stream().map(ErpUserController::view).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserView createUser(@Valid @RequestBody CreateUserRequest request) {
        String username = request.username().trim();
        String role = normalizeRole(request.role());
        if (users.existsByUsernameIgnoreCase(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists.");
        }
        ErpUser user = new ErpUser();
        user.username = username;
        user.passwordHash = encoder.encode(request.password());
        user.role = role;
        user.enabled = true;
        return view(users.save(user));
    }

    @PutMapping("/{id}")
    public UserView updateUser(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request,
            Authentication authentication) {
        ErpUser user = users.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ERP user not found."));
        String role = normalizeRole(request.role());
        boolean isSelf = user.username.equalsIgnoreCase(authentication.getName());
        if (isSelf && (!request.enabled() || !"ADMIN".equals(role))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot disable or demote your own account.");
        }
        if ("ADMIN".equals(user.role) && user.enabled
                && (!request.enabled() || !"ADMIN".equals(role))
                && users.countByRoleAndEnabledTrue("ADMIN") <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "At least one active administrator must remain.");
        }
        user.role = role;
        user.enabled = request.enabled();
        if (request.password() != null && !request.password().isBlank()) {
            if (request.password().length() < 12 || request.password().length() > 72) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be 12 to 72 characters.");
            }
            user.passwordHash = encoder.encode(request.password());
        }
        return view(users.save(user));
    }

    private static String normalizeRole(String role) {
        String normalized = role == null ? "" : role.trim().toUpperCase(Locale.ROOT);
        if (!ROLES.contains(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported ERP role.");
        }
        return normalized;
    }

    private static UserView view(ErpUser user) {
        return new UserView(user.id, user.username, user.role, user.enabled);
    }
}

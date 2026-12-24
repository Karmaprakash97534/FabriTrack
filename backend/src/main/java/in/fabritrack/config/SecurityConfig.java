package in.fabritrack.config;

import in.fabritrack.model.Customer;
import in.fabritrack.repo.CustomerRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
public class SecurityConfig {
    private static final String SESSION_CUSTOMER_ID = "FABRITRACK_CUSTOMER_ID";

    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    UserDetailsService userDetailsService(
            @Value("${ADMIN_USERNAME:admin}") String adminUsername,
            @Value("${ADMIN_PASSWORD:}") String adminPassword,
            @Value("${STOREKEEPER_USERNAME:}") String storekeeperUsername,
            @Value("${STOREKEEPER_PASSWORD:}") String storekeeperPassword,
            @Value("${PRODUCTION_MANAGER_USERNAME:}") String productionManagerUsername,
            @Value("${PRODUCTION_MANAGER_PASSWORD:}") String productionManagerPassword,
            @Value("${ACCOUNTANT_USERNAME:}") String accountantUsername,
            @Value("${ACCOUNTANT_PASSWORD:}") String accountantPassword,
            PasswordEncoder encoder) {
        String normalizedAdminUsername = normalizeUsername(adminUsername, "ADMIN_USERNAME");
        if (adminPassword == null || adminPassword.isBlank()) {
            throw new IllegalStateException("ADMIN_PASSWORD environment variable must be set before starting FabriTrack.");
        }
        List<UserDetails> users = new ArrayList<>();
        users.add(User.withUsername(normalizedAdminUsername).password(encoder.encode(adminPassword)).roles("ADMIN").build());
        addRoleUser(users, storekeeperUsername, storekeeperPassword, "STOREKEEPER", encoder);
        addRoleUser(users, productionManagerUsername, productionManagerPassword, "PRODUCTION_MANAGER", encoder);
        addRoleUser(users, accountantUsername, accountantPassword, "ACCOUNTANT", encoder);
        Set<String> usernames = new HashSet<>();
        for (UserDetails user : users) {
            if (!usernames.add(user.getUsername().trim().toLowerCase(java.util.Locale.ROOT))) {
                throw new IllegalStateException("ERP login usernames must be unique.");
            }
        }
        return new InMemoryUserDetailsManager(users);
    }

    private void addRoleUser(List<UserDetails> users, String username, String password,
            String role, PasswordEncoder encoder) {
        boolean hasUsername = username != null && !username.isBlank();
        boolean hasPassword = password != null && !password.isBlank();
        if (!hasUsername && !hasPassword) return;
        if (!hasUsername || !hasPassword) {
            throw new IllegalStateException(role + " login requires both username and password environment variables.");
        }
        users.add(User.withUsername(normalizeUsername(username, role + "_USERNAME"))
            .password(encoder.encode(password)).roles(role).build());
    }

    private String normalizeUsername(String username, String propertyName) {
        if (username == null || username.isBlank()) {
            throw new IllegalStateException(propertyName + " environment variable must be set and non-blank.");
        }
        String normalized = username.trim();
        if (normalized.length() > 80 || normalized.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalStateException(propertyName + " must be at most 80 characters and contain no internal whitespace.");
        }
        return normalized;
    }

    @Bean
    AuthenticationSuccessHandler googleLoginSuccessHandler(
            CustomerRepository customers, PasswordEncoder passwordEncoder) {
        return (HttpServletRequest request, HttpServletResponse response, Authentication authentication)
                -> completeGoogleLogin(request, response, authentication, customers, passwordEncoder);
    }

    private void completeGoogleLogin(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication, CustomerRepository customers, PasswordEncoder passwordEncoder)
            throws IOException, ServletException {
        if (!(authentication instanceof OAuth2AuthenticationToken oauth)
                || !"google".equals(oauth.getAuthorizedClientRegistrationId())) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Google sign-in could not be verified.");
            return;
        }
        OAuth2User googleUser = oauth.getPrincipal();

        String email = googleUser.getAttribute("email");
        Boolean emailVerified = googleUser.getAttribute("email_verified");
        String subject = googleUser.getAttribute("sub");
        String name = googleUser.getAttribute("name");
        if (email == null || !Boolean.TRUE.equals(emailVerified) || subject == null || subject.isBlank()) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Google did not provide a verified email address.");
            return;
        }

        Customer customer = customers.findByEmailIgnoreCase(email.trim())
            .orElseGet(() -> {
                Customer created = new Customer();
                created.email = email.trim().toLowerCase(java.util.Locale.ROOT);
                created.fullName = (name == null || name.isBlank()) ? created.email : name.trim();
                created.phone = "Not provided";
                created.passwordHash = passwordEncoder.encode(UUID.randomUUID().toString());
                return created;
            });

        if (customer.googleSubject != null && !customer.googleSubject.equals(subject)) {
            response.sendError(HttpServletResponse.SC_CONFLICT, "This customer account is linked to a different Google account.");
            return;
        }
        customer.googleSubject = subject;
        if (customer.fullName == null || customer.fullName.isBlank()) {
            customer.fullName = (name == null || name.isBlank()) ? email.trim() : name.trim();
        }
        customers.save(customer);

        request.changeSessionId();
        request.getSession(true).setAttribute(SESSION_CUSTOMER_ID, customer.id);
        response.sendRedirect("/customer.html");
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            AuthenticationSuccessHandler googleLoginSuccessHandler) throws Exception {
        http
            .csrf(csrf -> csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/demo", "/landing.js", "/site.css", "/style.css",
                    "/favicon.ico", "/favicon.svg", "/assets/**", "/images/**", "/privacy.html", "/terms.html", "/login.html", "/customer.html",
                    "/customer.js", "/error", "/csrf", "/robots.txt", "/sitemap.xml").permitAll()
                .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                .requestMatchers("/api/customer/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/enquiries").permitAll()
                .requestMatchers("/admin.html", "/app.js").hasRole("ADMIN")
                .requestMatchers("/erp.html", "/erp.js").hasAnyRole("ADMIN", "STOREKEEPER", "PRODUCTION_MANAGER", "ACCOUNTANT")
                // Shared operational dashboard and read-only reference data.
                .requestMatchers(HttpMethod.GET, "/api/erp/session", "/api/erp/summary").hasAnyRole("ADMIN", "STOREKEEPER", "PRODUCTION_MANAGER", "ACCOUNTANT")
                .requestMatchers(HttpMethod.GET, "/api/erp/materials", "/api/erp/suppliers")
                    .hasAnyRole("ADMIN", "STOREKEEPER", "PRODUCTION_MANAGER")
                .requestMatchers(HttpMethod.GET, "/api/erp/materials/*/movements")
                    .hasAnyRole("ADMIN", "STOREKEEPER", "PRODUCTION_MANAGER")
                // Storekeeper: inventory and purchasing operations, but not supplier payments or financial ledgers.
                .requestMatchers(HttpMethod.GET, "/api/erp/purchase-orders", "/api/erp/purchase-orders/*").hasAnyRole("ADMIN", "STOREKEEPER")
                .requestMatchers(HttpMethod.POST, "/api/erp/materials", "/api/erp/materials/*/movements",
                    "/api/erp/purchase-orders", "/api/erp/purchase-orders/*/receive", "/api/erp/purchase-orders/*/cancel").hasAnyRole("ADMIN", "STOREKEEPER")
                // Accountant read access to dispatch and finished-goods figures for reconciliation.
                .requestMatchers(HttpMethod.GET, "/api/erp/finished-goods", "/api/erp/dispatches",
                    "/api/erp/dispatches/**").hasAnyRole("ADMIN", "PRODUCTION_MANAGER", "ACCOUNTANT")
                // Accountant: invoicing, collections, expenses, supplier payments and financial reports.
                .requestMatchers("/api/erp/invoices/**", "/api/erp/expenses/**", "/api/erp/accounts/**")
                    .hasAnyRole("ADMIN", "ACCOUNTANT")
                .requestMatchers(HttpMethod.POST, "/api/erp/purchase-orders/*/payments",
                    "/api/erp/dispatches/*/invoices").hasAnyRole("ADMIN", "ACCOUNTANT")
                // Production manager: BOM, production execution, attendance, QC, finished goods and dispatch.
                .requestMatchers("/api/erp/bom/**", "/api/erp/material-requirements/**",
                    "/api/erp/production-orders/**", "/api/erp/job-cards/**", "/api/erp/attendance/**",
                    "/api/erp/finished-goods").hasAnyRole("ADMIN", "PRODUCTION_MANAGER")
                .requestMatchers(HttpMethod.POST, "/api/erp/production-orders/*/dispatches")
                    .hasAnyRole("ADMIN", "PRODUCTION_MANAGER")
                .requestMatchers("/api/erp/**").hasRole("ADMIN")
                .requestMatchers("/api/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form.loginPage("/login.html").loginProcessingUrl("/login")
                .successHandler((request, response, authentication) -> {
                    boolean admin = authentication.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
                    response.sendRedirect(admin ? "/admin.html" : "/erp.html");
                })
                .failureUrl("/login.html?error").permitAll())
            .oauth2Login(oauth -> oauth.loginPage("/customer.html")
                .successHandler(googleLoginSuccessHandler))
            .logout(logout -> logout.logoutSuccessUrl("/login.html?logout").permitAll());
        return http.build();
    }
}

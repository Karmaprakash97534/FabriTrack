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
            @Value("${ADMIN_USERNAME:admin}") String username,
            @Value("${ADMIN_PASSWORD:}") String password,
            PasswordEncoder encoder) {
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("ADMIN_PASSWORD environment variable must be set before starting FabriTrack.");
        }
        return new InMemoryUserDetailsManager(
            User.withUsername(username).password(encoder.encode(password)).roles("ADMIN").build()
        );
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
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/demo", "/catalogue", "/landing.js", "/site.css", "/style.css",
                    "/favicon.ico", "/favicon.svg", "/assets/**", "/images/**", "/privacy.html", "/terms.html", "/login.html", "/customer.html",
                    "/customer.js", "/error", "/csrf", "/robots.txt", "/sitemap.xml").permitAll()
                .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                .requestMatchers("/api/customer/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/public/workshops").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/public/workshops/match").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/enquiries").permitAll()
                .requestMatchers("/admin.html", "/app.js", "/sales-crm.js").hasRole("ADMIN")
                .requestMatchers("/api/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form.loginPage("/login.html").loginProcessingUrl("/login")
                .defaultSuccessUrl("/admin.html", true).failureUrl("/login.html?error").permitAll())
            .oauth2Login(oauth -> oauth.loginPage("/customer.html")
                .successHandler(googleLoginSuccessHandler))
            .logout(logout -> logout.logoutSuccessUrl("/login.html?logout").permitAll());
        return http.build();
    }
}

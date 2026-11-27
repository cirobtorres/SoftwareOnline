package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.domain.UserRole;
import br.com.softwareonline.store.repository.UserRepository;
import br.com.softwareonline.store.validation.PasswordPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * Super user seed (SPEC §5.2). On EVERY start, makes sure the SUPER_ADMIN of
 * BOOTSTRAP_ADMIN_EMAIL / BOOTSTRAP_ADMIN_PASSWORD exists:
 * - e-mail unknown and no SUPER_ADMIN yet -> creates it (BCrypt, e-mail verified);
 * - e-mail belongs to an ADMIN and no SUPER_ADMIN yet -> promotes it (password untouched);
 * - e-mail already is the SUPER_ADMIN -> nothing (the password is NEVER overwritten: changing
 *   BOOTSTRAP_ADMIN_PASSWORD later has no effect; use "esqueci minha senha");
 * - another user already is the SUPER_ADMIN -> nothing, error in the log (there is only one;
 *   changing the super user is a manual operation).
 * The password is only read to create the user, is validated against the policy and never logged.
 */
@Component
public class BootstrapAdmin implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(BootstrapAdmin.class);

    /** What the seed did (for logs and tests). */
    enum Outcome { CREATED, PROMOTED, ALREADY_EXISTS, SKIPPED }

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties properties;
    private final Clock clock;

    public BootstrapAdmin(UserRepository users, PasswordEncoder passwordEncoder, AuthProperties properties, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureSuperAdmin();
    }

    Outcome ensureSuperAdmin() {
        AuthProperties.Bootstrap bootstrap = properties.bootstrap();
        String email = bootstrap == null ? null : User.normalizeEmail(bootstrap.email());
        Optional<User> currentSuper = users.findFirstByRole(UserRole.SUPER_ADMIN);

        if (email == null || email.isBlank()) {
            if (currentSuper.isEmpty()) {
                log.warn("No SUPER_ADMIN exists and BOOTSTRAP_ADMIN_EMAIL is not set: nobody can invite admins");
            }
            return Outcome.SKIPPED;
        }

        Optional<User> existing = users.findByEmail(email);
        if (existing.isPresent() && existing.get().isSuperAdmin()) {
            return Outcome.ALREADY_EXISTS;
        }
        if (currentSuper.isPresent()) {
            log.error("BOOTSTRAP_ADMIN_EMAIL {} is not the super user ({} is). Nothing changed: there is only one SUPER_ADMIN",
                    email, currentSuper.get().getEmail());
            return Outcome.SKIPPED;
        }

        if (existing.isPresent()) {
            existing.get().promoteToSuperAdmin();
            users.saveAndFlush(existing.get());
            log.info("Super user: existing admin {} promoted to SUPER_ADMIN", email);
            return Outcome.PROMOTED;
        }

        String password = bootstrap.password();
        List<String> missing = PasswordPolicy.missing(password);
        if (password == null || password.isBlank() || !missing.isEmpty()) {
            log.error("BOOTSTRAP_ADMIN_PASSWORD is missing or does not meet the password policy ({}): super user NOT created",
                    password == null || password.isBlank() ? "not set" : missing);
            return Outcome.SKIPPED;
        }

        try {
            users.saveAndFlush(User.superAdmin(email, passwordEncoder.encode(password), clock.instant()));
        } catch (DataIntegrityViolationException e) {
            log.info("Super user was created by another instance");
            return Outcome.SKIPPED;
        }
        log.info("Super user created: {} (SUPER_ADMIN). BOOTSTRAP_ADMIN_PASSWORD is no longer used", email);
        return Outcome.CREATED;
    }
}

package com.talentflow.app.security;

import com.talentflow.app.entity.User;
import io.jmix.core.DataManager;
import io.jmix.core.security.UserRepository;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * JMIX {@link UserRepository} backed by JMIX's own {@link DataManager}.
 *
 * <p>Uses {@code DataManager} rather than {@code @PersistenceContext} / Spring
 * Data JPA to avoid the bootstrap-ordering conflict between JMIX's EclipseLink
 * entity-manager factory and Spring Boot's standard JPA auto-configuration.
 *
 * <p>{@code @Lazy} on the {@code DataManager} injection defers its resolution
 * until the first authentication call, safely after the full context is ready.
 */
@Service
public class AppUserRepository implements UserRepository {

    /** Resolved lazily to avoid circular-dependency during context startup. */
    private final DataManager dataManager;

    /** Synthetic principal for JMIX internal system-level operations. */
    private final UserDetails systemUser = syntheticUser("system");

    /** Synthetic principal for unauthenticated (public) requests. */
    private final UserDetails anonymousUser = syntheticUser("anonymous");

    public AppUserRepository(@Lazy DataManager dataManager) {
        this.dataManager = dataManager;
    }

    // ── Spring Security UserDetailsService ────────────────────────────────────

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return dataManager.load(User.class)
                .query("select u from User_ u where u.username = :username and u.deleteTs is null")
                .parameter("username", username)
                .optional()
                .orElseThrow(() -> new UsernameNotFoundException(
                        "No user found with username: " + username));
    }

    // ── JMIX UserRepository extras ────────────────────────────────────────────

    @Override
    public UserDetails getSystemUser() {
        return systemUser;
    }

    @Override
    public UserDetails getAnonymousUser() {
        return anonymousUser;
    }

    @Override
    public List<? extends UserDetails> getByUsernameLike(String username) {
        return dataManager.load(User.class)
                .query("select u from User_ u where lower(u.username) like lower(:pattern) and u.deleteTs is null")
                .parameter("pattern", "%" + username + "%")
                .list();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static User syntheticUser(String name) {
        User u = new User();
        u.setUsername(name);
        u.setPassword("{noop}disabled");
        u.setActive(false);   // disabled — must not pass authentication
        return u;
    }
}

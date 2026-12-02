package com.elwinsh.store.security;

import com.elwinsh.store.entity.User;
import com.elwinsh.store.repository.UserRepository;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Tells Spring Security how to load a staff account from our custom MariaDB `users` table instead
 * of Spring's default in-memory or fixed JDBC tables.
 *
 * <p>Because this class is annotated with @Service and implements UserDetailsService, Spring Boot
 * detects and wires it into the authentication pipeline automatically.
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Called automatically by Spring Security when someone submits POST /login.
     *
     * <p>NOTE: We do NOT verify the password here! We only load the user (with their BCrypt hash)
     * and return it. Spring Security compares the submitted password against `passwordHash` using
     * our PasswordEncoder bean, and checks `isEnabled()`.
     */
    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // Uses LEFT JOIN FETCH so both User and Branch load in 1 SQL query
        // (and OWNER still loads cleanly even though branch_id is NULL)
        User user =
                userRepository
                        .findByUsernameWithBranch(username)
                        .orElseThrow(
                                () -> new UsernameNotFoundException("User not found: " + username));

        return new CustomUserDetails(user);
    }
}

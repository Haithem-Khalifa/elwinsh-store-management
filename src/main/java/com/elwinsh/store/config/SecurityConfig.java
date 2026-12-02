package com.elwinsh.store.config;

import com.elwinsh.store.security.CustomAuthSuccessHandler;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Central security rulebook: defines password hashing, URL role permissions, login/logout behavior,
 * and 403 Access Denied routing.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomAuthSuccessHandler successHandler;

    public SecurityConfig(CustomAuthSuccessHandler successHandler) {
        this.successHandler = successHandler;
    }

    /**
     * Registers BCrypt for one-way salted password hashing. Used automatically by Spring Security
     * at login and injected into services when Managers/Owners create new staff accounts.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Defines the HTTP security filter chain.
     *
     * <p>CRITICAL RULE: requestMatchers are evaluated strictly TOP-TO-BOTTOM and stop at the FIRST
     * match. Always place specific paths (/pos/repairs/**, /dashboard/owner/**) BEFORE broader
     * prefixes (/pos/**, /dashboard/**).
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth ->
                        auth
                                // 1. Public Online Store pages & auth/error endpoints (no login
                                // required)
                                .requestMatchers(
                                        "/", "/store/**", "/login", "/access-denied", "/error")
                                .permitAll()

                                // Static files MUST be permitted, otherwise /login cannot load
                                // auth.css or logo.jpg
                                .requestMatchers("/css/**", "/js/**", "/images/**", "/favicon.ico")
                                .permitAll()

                                // 2. Specific role rules FIRST:
                                // Repair Desk includes TECHNICIAN; regular POS sales excludes
                                // TECHNICIAN
                                .requestMatchers("/pos/repairs/**")
                                .hasAnyRole("CASHIER", "TECHNICIAN", "MANAGER", "OWNER")
                                .requestMatchers("/pos/**")
                                .hasAnyRole("CASHIER", "MANAGER", "OWNER")

                                // Owner-only global settings & 3-branch analytics before general
                                // Manager dashboard
                                .requestMatchers("/dashboard/owner/**")
                                .hasRole("OWNER")
                                .requestMatchers("/dashboard/**")
                                .hasAnyRole("MANAGER", "OWNER")

                                // 3. Fallback: block any future/unspecified URL unless logged in
                                .anyRequest()
                                .authenticated())
                .formLogin(form ->
                        form
                                // GET /login renders our custom Thymeleaf login screen
                                // (AuthController)
                                .loginPage("/login")
                                // POST /login is handled internally by Spring Security (no
                                // @PostMapping needed)
                                .loginProcessingUrl("/login")
                                // Role-based redirect after valid credentials
                                .successHandler(successHandler)
                                // Adds ?error=true so login.html shows the red error banner via
                                // ${param.error}
                                .failureUrl("/login?error=true")
                                .permitAll())
                .logout(logout ->
                        logout
                                // Requires POST /logout + CSRF token (Spring blocks GET /logout to
                                // prevent CSRF logout attacks)
                                .logoutUrl("/logout")
                                .logoutSuccessUrl("/login?logout=true")
                                // Wipe server-side session data and instruct the browser to delete
                                // its session cookie
                                .invalidateHttpSession(true)
                                .deleteCookies("JSESSIONID")
                                .permitAll())
                .exceptionHandling(ex ->
                        ex
                                // 403 Forbidden (logged-in user lacks required role) -> custom
                                // Access Denied page
                                // Note: 401 Unauthenticated (guest) is automatically redirected to
                                // /login instead
                                .accessDeniedPage("/access-denied"));

        return http.build();
    }
}

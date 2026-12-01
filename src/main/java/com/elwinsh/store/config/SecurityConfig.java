package com.elwinsh.store.config;

import com.elwinsh.store.security.CustomAuthSuccessHandler;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomAuthSuccessHandler successHandler;

    public SecurityConfig(CustomAuthSuccessHandler successHandler) {
        this.successHandler = successHandler;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth ->
                        auth
                                // 1. Public Online Store & Static Resources
                                .requestMatchers(
                                        "/", "/store/**", "/login", "/access-denied", "/error")
                                .permitAll()
                                .requestMatchers("/css/**", "/js/**", "/images/**", "/favicon.ico")
                                .permitAll()

                                // 2. Specific role rules FIRST (evaluated top-to-bottom)
                                .requestMatchers("/pos/repairs/**")
                                .hasAnyRole("CASHIER", "TECHNICIAN", "MANAGER", "OWNER")
                                .requestMatchers("/pos/**")
                                .hasAnyRole("CASHIER", "MANAGER", "OWNER")
                                .requestMatchers("/dashboard/owner/**")
                                .hasRole("OWNER")
                                .requestMatchers("/dashboard/**")
                                .hasAnyRole("MANAGER", "OWNER")

                                // 3. Any other URL requires authentication
                                .anyRequest()
                                .authenticated())
                .formLogin(form ->
                        form.loginPage("/login")
                                .loginProcessingUrl("/login")
                                .successHandler(successHandler)
                                .failureUrl("/login?error=true")
                                .permitAll())
                .logout(logout ->
                        logout.logoutUrl("/logout")
                                .logoutSuccessUrl("/login?logout=true")
                                .invalidateHttpSession(true)
                                .deleteCookies("JSESSIONID")
                                .permitAll())
                .exceptionHandling(ex -> ex.accessDeniedPage("/access-denied"));

        return http.build();
    }
}

package com.elwinsh.store.security;

import com.elwinsh.store.entity.enums.Role;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Runs immediately after a successful login to redirect each staff role to its own starting
 * workspace instead of one hardcoded URL.
 */
@Component
public class CustomAuthSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        // authentication.getPrincipal() holds the exact CustomUserDetails built during login
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        Role role = user.getRole();

        // Exhaustive switch expression: the compiler forces us to cover every Role enum value
        String targetUrl =
                switch (role) {
                    case OWNER, MANAGER -> "/dashboard";
                    case CASHIER -> "/pos";
                    case TECHNICIAN -> "/pos/repairs";
                };

        // Prepending contextPath keeps redirects safe if the app is ever deployed under a subpath
        response.sendRedirect(request.getContextPath() + targetUrl);
    }
}

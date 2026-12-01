package com.elwinsh.store.security;

import com.elwinsh.store.entity.enums.Role;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        CustomUserDetails user = (CustomUserDetails) authentication.getPrincipal();
        Role role = user.getRole();

        String targetUrl =
                switch (role) {
                    case OWNER, MANAGER -> "/dashboard";
                    case CASHIER -> "/pos";
                    case TECHNICIAN -> "/pos/repairs";
                };

        response.sendRedirect(request.getContextPath() + targetUrl);
    }
}

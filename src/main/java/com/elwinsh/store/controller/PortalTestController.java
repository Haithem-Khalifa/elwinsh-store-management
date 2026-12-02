package com.elwinsh.store.controller;

import com.elwinsh.store.security.CustomUserDetails;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Temporary placeholder routes for POS and Dashboard so we can verify role-based access and branch
 * context before building the real screens in Phases 6 and 7. @AuthenticationPrincipal injects our
 * logged-in CustomUserDetails directly from Spring Security (or null if the visitor is an
 * unauthenticated guest).
 */
@Controller
public class PortalTestController {

    @GetMapping("/pos")
    public String posHome(@AuthenticationPrincipal CustomUserDetails user, Model model) {
        return renderPortal(
                model, user, "POS Sales Screen (/pos)", "Allowed: CASHIER, MANAGER, OWNER");
    }

    @GetMapping("/pos/repairs")
    public String repairsHome(@AuthenticationPrincipal CustomUserDetails user, Model model) {
        return renderPortal(
                model,
                user,
                "Repair Desk (/pos/repairs)",
                "Allowed: CASHIER, TECHNICIAN, MANAGER, OWNER");
    }

    @GetMapping("/dashboard")
    public String dashboardHome(@AuthenticationPrincipal CustomUserDetails user, Model model) {
        return renderPortal(
                model, user, "Management Dashboard (/dashboard)", "Allowed: MANAGER, OWNER");
    }

    @GetMapping("/dashboard/owner")
    public String ownerHome(@AuthenticationPrincipal CustomUserDetails user, Model model) {
        return renderPortal(
                model, user, "Owner Settings & Reports (/dashboard/owner)", "Allowed: OWNER only");
    }

    private String renderPortal(Model model, CustomUserDetails user, String title, String rule) {
        model.addAttribute("pageTitle", title);
        model.addAttribute("accessRule", rule);
        model.addAttribute("currentUser", user);
        return "auth/portal-test";
    }
}

package com.elwinsh.store.controller;

import com.elwinsh.store.dto.StoreSettingsFormDto;
import com.elwinsh.store.security.CustomUserDetails;
import com.elwinsh.store.service.DashboardService;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Owner-only controller mapped under `/dashboard/owner/**`.
 *
 * <p>SecurityConfig enforces `.requestMatchers("/dashboard/owner/**").hasRole("OWNER")` BEFORE
 * `/dashboard/**`, so any Branch Manager, Cashier, or Technician hitting these URLs is
 * automatically blocked with 403 Access Denied before this controller even executes.
 */
@Controller
@RequestMapping("/dashboard/owner")
public class OwnerController {

    private final DashboardService dashboardService;

    public OwnerController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    // Convenience redirect so visiting `/dashboard/owner` directly opens the Owner Control Center
    @GetMapping
    public String ownerRoot() {
        return "redirect:/dashboard/owner/settings";
    }

    /**
     * Renders the Owner Control Center: 1. Editable Global Store Settings (`tax_rate`,
     * `slow_moving_days`, bilingual receipt footers). 2. Side-by-side 3-branch revenue, profit, and
     * low-stock comparison report.
     */
    @GetMapping("/settings")
    public String ownerSettings(
            @RequestParam(required = false, defaultValue = "30d") String period,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("settingsForm", dashboardService.getStoreSettingsForm());
        model.addAttribute("selectedPeriod", period);
        model.addAttribute("branchComparisons", dashboardService.getBranchComparisons(period));
        return "dashboard/owner-settings";
    }

    /**
     * Persists updated global settings into `store_settings`. New VAT rates and receipt footers
     * take effect immediately on the next POS checkout.
     */
    @PostMapping("/settings")
    public String saveSettings(
            @ModelAttribute("settingsForm") StoreSettingsFormDto settingsForm,
            RedirectAttributes redirectAttributes) {
        try {
            dashboardService.updateStoreSettings(settingsForm);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Global store settings saved! Changes apply immediately to POS receipts and"
                        + " alerts.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/dashboard/owner/settings";
    }
}

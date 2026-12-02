package com.elwinsh.store.controller;

import com.elwinsh.store.dto.ProductFormDto;
import com.elwinsh.store.dto.StaffCreateRequest;
import com.elwinsh.store.entity.BranchInventory;
import com.elwinsh.store.entity.Product;
import com.elwinsh.store.entity.User;
import com.elwinsh.store.entity.enums.Role;
import com.elwinsh.store.security.CustomUserDetails;
import com.elwinsh.store.service.DashboardService;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Optional;

/**
 * Handles all Management Dashboard routes under `/dashboard/**`.
 *
 * <p>Protected by SecurityConfig: only `MANAGER` and `OWNER` can reach these endpoints (`CASHIER`
 * and `TECHNICIAN` receive 403 Access Denied).
 *
 * <p>Every branch-scoped method calls `dashboardService.resolveBranchScope(currentUser, branchId)`
 * so a Branch Manager can never view or modify another branch by editing `?branchId=` in the URL.
 */
@Controller
@RequestMapping("/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    // =========================================================
    // 1. Overview Analytics & Alerts Dashboard (`/dashboard`)
    // =========================================================

    /**
     * Main dashboard landing page showing KPIs, alert previews, recent sales, and (for OWNER) a
     * side-by-side 3-branch performance comparison table.
     */
    @GetMapping
    public String overview(
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false, defaultValue = "30d") String period,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Long scopeBranchId = dashboardService.resolveBranchScope(currentUser, branchId);
        int slowMovingDays = dashboardService.getSlowMovingDaysSetting();

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("allBranches", dashboardService.getAllBranches());
        model.addAttribute("selectedBranchId", scopeBranchId);
        model.addAttribute("scopeName", dashboardService.getScopeDisplayName(scopeBranchId));
        model.addAttribute("selectedPeriod", period);

        model.addAttribute("summary", dashboardService.getSummary(scopeBranchId, period));
        model.addAttribute("recentSales", dashboardService.getRecentSales(scopeBranchId, period));

        // Preview top 6 alerts right on the overview page; full lists live on
        // `/dashboard/inventory`
        model.addAttribute(
                "lowStockPreview",
                dashboardService.getLowStockAlerts(scopeBranchId).stream().limit(6).toList());
        model.addAttribute(
                "slowMovingPreview",
                dashboardService.getSlowMovingAlerts(scopeBranchId, slowMovingDays).stream()
                        .limit(6)
                        .toList());

        // Only OWNER sees the 3-branch comparison table
        if (currentUser.getRole() == Role.OWNER) {
            model.addAttribute("branchComparisons", dashboardService.getBranchComparisons(period));
        }

        return "dashboard/index";
    }

    // =========================================================
    // 2. Inventory Restocking & Stock Alerts (`/dashboard/inventory`)
    // =========================================================

    /**
     * Displays branch stock levels with 3 filter tabs: - "all": every active product stocked in the
     * scoped branch(es) - "low": items where `quantity <= reorderLevel` - "slow": in-stock items
     * unsold for `slow_moving_days` (or never sold)
     */
    @GetMapping("/inventory")
    public String inventory(
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false, defaultValue = "all") String tab,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Long scopeBranchId = dashboardService.resolveBranchScope(currentUser, branchId);
        int slowMovingDays = dashboardService.getSlowMovingDaysSetting();

        List<BranchInventory> allItems = dashboardService.getInventoryList(scopeBranchId);
        List<BranchInventory> lowStockItems = dashboardService.getLowStockAlerts(scopeBranchId);
        List<BranchInventory> slowMovingItems =
                dashboardService.getSlowMovingAlerts(scopeBranchId, slowMovingDays);

        List<BranchInventory> displayedItems =
                switch (tab.toLowerCase()) {
                    case "low" -> lowStockItems;
                    case "slow" -> slowMovingItems;
                    default -> allItems;
                };

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("allBranches", dashboardService.getAllBranches());
        model.addAttribute("selectedBranchId", scopeBranchId);
        model.addAttribute("scopeName", dashboardService.getScopeDisplayName(scopeBranchId));
        model.addAttribute("activeTab", tab);
        model.addAttribute("slowMovingDays", slowMovingDays);

        model.addAttribute("inventoryList", displayedItems);
        model.addAttribute("allCount", allItems.size());
        model.addAttribute("lowCount", lowStockItems.size());
        model.addAttribute("slowCount", slowMovingItems.size());

        return "dashboard/inventory";
    }

    /**
     * Inline stock restock / reorder-threshold update using Post/Redirect/Get (PRG). Preserves the
     * user's current `tab` and `branchId` query params so the table doesn't jump back to default.
     */
    @PostMapping("/inventory/{id}/update")
    public String updateInventory(
            @PathVariable Long id,
            @RequestParam int quantity,
            @RequestParam int reorderLevel,
            @RequestParam(required = false) Long returnBranchId,
            @RequestParam(required = false, defaultValue = "all") String returnTab,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            RedirectAttributes redirectAttributes) {
        try {
            BranchInventory updated =
                    dashboardService.updateInventory(id, quantity, reorderLevel, currentUser);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Updated stock for "
                            + updated.getProduct().getNameEn()
                            + " ("
                            + updated.getBranch().getNameEn()
                            + ") to "
                            + updated.getQuantity()
                            + " units.");
        } catch (SecurityException ex) {
            return "redirect:/access-denied";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }

        // RedirectAttributes.addAttribute(...) appends clean URL query params instead of manual
        // string concat
        redirectAttributes.addAttribute("tab", returnTab);
        if (currentUser.getBranchId() == null && returnBranchId != null) {
            redirectAttributes.addAttribute("branchId", returnBranchId);
        }
        return "redirect:/dashboard/inventory";
    }

    // =========================================================
    // 3. Master Product Catalog CRUD (`/dashboard/products/**`)
    // =========================================================

    @GetMapping("/products")
    public String productList(@AuthenticationPrincipal CustomUserDetails currentUser, Model model) {
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("products", dashboardService.getAllProductsForManagement());
        return "dashboard/products";
    }

    /** Renders the shared `product-form.html` in CREATE mode (`isEdit = false`). */
    @GetMapping("/products/new")
    public String newProductForm(
            @AuthenticationPrincipal CustomUserDetails currentUser, Model model) {
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("productForm", new ProductFormDto());
        model.addAttribute("categories", dashboardService.getAllCategories());
        model.addAttribute("isEdit", false);
        model.addAttribute("formAction", "/dashboard/products/new");
        return "dashboard/product-form";
    }

    @PostMapping("/products/new")
    public String createProduct(
            @ModelAttribute("productForm") ProductFormDto productForm,
            RedirectAttributes redirectAttributes) {
        try {
            Product created = dashboardService.createProduct(productForm);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Product '"
                            + created.getNameEn()
                            + "' created and initialized across all 3 branches (0 stock).");
            return "redirect:/dashboard/products";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/dashboard/products/new";
        }
    }

    /**
     * Renders the exact same `product-form.html` template in EDIT mode (`isEdit = true`),
     * pre-populated with the existing product's values via `ProductFormDto.fromEntity(...)`.
     */
    @GetMapping("/products/{id}/edit")
    public String editProductForm(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Optional<Product> productOpt = dashboardService.getProductById(id);
        if (productOpt.isEmpty()) {
            return "redirect:/dashboard/products";
        }

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("productForm", ProductFormDto.fromEntity(productOpt.get()));
        model.addAttribute("categories", dashboardService.getAllCategories());
        model.addAttribute("isEdit", true);
        model.addAttribute("formAction", "/dashboard/products/" + id + "/edit");
        return "dashboard/product-form";
    }

    @PostMapping("/products/{id}/edit")
    public String updateProduct(
            @PathVariable Long id,
            @ModelAttribute("productForm") ProductFormDto productForm,
            RedirectAttributes redirectAttributes) {
        try {
            Product updated = dashboardService.updateProduct(id, productForm);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Product '" + updated.getNameEn() + "' updated successfully.");
            return "redirect:/dashboard/products";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/dashboard/products/" + id + "/edit";
        }
    }

    /** Soft-deletes or reactivates a product (`active = !active`). */
    @PostMapping("/products/{id}/toggle")
    public String toggleProductActive(
            @PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            Product updated = dashboardService.toggleProductActive(id);
            String state =
                    updated.isActive()
                            ? "reactivated"
                            : "deactivated (hidden from Online Store & POS)";
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Product '" + updated.getNameEn() + "' has been " + state + ".");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/dashboard/products";
    }

    // =========================================================
    // 4. Staff Management (`/dashboard/staff/**`)
    // =========================================================

    @GetMapping("/staff")
    public String staffList(
            @RequestParam(required = false) Long branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Long scopeBranchId = dashboardService.resolveBranchScope(currentUser, branchId);

        // UI role guardrail (also strictly enforced server-side inside
        // DashboardService.createStaff):
        // OWNER can create any role; MANAGER can only create CASHIER or TECHNICIAN.
        List<Role> allowedRoles =
                (currentUser.getRole() == Role.OWNER)
                        ? List.of(Role.CASHIER, Role.TECHNICIAN, Role.MANAGER, Role.OWNER)
                        : List.of(Role.CASHIER, Role.TECHNICIAN);

        StaffCreateRequest form = new StaffCreateRequest();
        form.setBranchId(scopeBranchId);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("allBranches", dashboardService.getAllBranches());
        model.addAttribute("selectedBranchId", scopeBranchId);
        model.addAttribute("scopeName", dashboardService.getScopeDisplayName(scopeBranchId));
        model.addAttribute("staffList", dashboardService.getStaffList(currentUser, scopeBranchId));
        model.addAttribute("allowedRoles", allowedRoles);
        model.addAttribute("staffForm", form);
        return "dashboard/staff";
    }

    @PostMapping("/staff/new")
    public String createStaff(
            @ModelAttribute("staffForm") StaffCreateRequest staffForm,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            RedirectAttributes redirectAttributes) {
        try {
            User created = dashboardService.createStaff(staffForm, currentUser);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Staff account '"
                            + created.getUsername()
                            + "' ("
                            + created.getRole()
                            + ") created successfully.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/dashboard/staff";
    }

    @PostMapping("/staff/{id}/toggle")
    public String toggleStaffActive(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            RedirectAttributes redirectAttributes) {
        try {
            User updated = dashboardService.toggleStaffActive(id, currentUser);
            String state = updated.isActive() ? "reactivated" : "deactivated (login blocked)";
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Account '" + updated.getUsername() + "' has been " + state + ".");
        } catch (SecurityException ex) {
            return "redirect:/access-denied";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/dashboard/staff";
    }
}

package com.elwinsh.store.controller;

import com.elwinsh.store.dto.ProductCatalogDto;
import com.elwinsh.store.entity.RepairTicket;
import com.elwinsh.store.entity.Warranty;
import com.elwinsh.store.security.CustomUserDetails;
import com.elwinsh.store.service.StoreService;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Optional;

/**
 * Handles all public Online Store HTTP requests (`/` and `/store/**`). No login is required; if a
 * staff member IS logged in, `@AuthenticationPrincipal` injects their `CustomUserDetails` so the
 * navbar can show a quick link to their portal instead of "Staff Login".
 */
@Controller
public class StoreController {

    private final StoreService storeService;

    public StoreController(StoreService storeService) {
        this.storeService = storeService;
    }

    /**
     * Maps both `/` and `/store` to the main product catalog. `@RequestParam(required = false)`
     * reads optional URL query strings like `/store?categoryId=1&sort=price_desc`.
     */
    @GetMapping({"/", "/store"})
    public String catalog(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false, defaultValue = "all") String availability,
            @RequestParam(required = false, defaultValue = "name_asc") String sort,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        model.addAttribute("categories", storeService.getAllCategories());
        model.addAttribute(
                "products", storeService.getCatalog(categoryId, q, branchId, availability, sort));
        model.addAttribute("branches", storeService.getAllBranches());

        // Echo filter parameters back into the Model so dropdowns, search input, and category pills
        // remember the user's current selection after the page reloads
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("selectedBranchId", branchId);
        model.addAttribute("selectedAvailability", availability);
        model.addAttribute("selectedSort", sort);
        model.addAttribute("searchQuery", q);
        model.addAttribute("currentUser", currentUser);
        return "store/index";
    }

    /**
     * `@PathVariable Long id` extracts `{id}` directly from the URL path (e.g.,
     * `/store/products/7`). Redirects cleanly to `/store` if the product does not exist or was
     * deactivated.
     */
    @GetMapping("/store/products/{id}")
    public String productDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Optional<ProductCatalogDto> item = storeService.getProductDetail(id);
        if (item.isEmpty()) {
            return "redirect:/store";
        }
        model.addAttribute("item", item.get());
        model.addAttribute("currentUser", currentUser);
        return "store/product-detail";
    }

    /**
     * Public repair status tracker. The `searched` boolean tells Thymeleaf whether to show the "Not
     * Found" message (only after the user actually submitted a code, not on the initial empty page
     * visit).
     */
    @GetMapping("/store/track-repair")
    public String trackRepair(
            @RequestParam(required = false) String code,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        model.addAttribute("searchCode", code);
        model.addAttribute("currentUser", currentUser);

        if (code != null && !code.isBlank()) {
            Optional<RepairTicket> ticket = storeService.findRepairByTrackingCode(code);
            model.addAttribute("ticket", ticket.orElse(null));
            model.addAttribute("searched", true);
        } else {
            model.addAttribute("searched", false);
        }
        return "store/track-repair";
    }

    /**
     * Public warranty lookup supporting two search modes: single serial number OR customer phone.
     * Converting the single `Optional<Warranty>` into a 0-or-1-element `List<Warranty>` lets the
     * Thymeleaf template render both modes with one unified `th:each` loop.
     */
    @GetMapping("/store/warranty")
    public String checkWarranty(
            @RequestParam(required = false) String query,
            @RequestParam(required = false, defaultValue = "serial") String type,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        model.addAttribute("searchQuery", query);
        model.addAttribute("searchType", type);
        model.addAttribute("currentUser", currentUser);

        if (query != null && !query.isBlank()) {
            List<Warranty> results =
                    "phone".equals(type)
                            ? storeService.findWarrantiesByPhone(query)
                            : storeService
                                    .findWarrantyBySerial(query)
                                    .map(List::of)
                                    .orElse(List.of());
            model.addAttribute("warranties", results);
            model.addAttribute("searched", true);
        } else {
            model.addAttribute("searched", false);
        }
        return "store/warranty-check";
    }
}

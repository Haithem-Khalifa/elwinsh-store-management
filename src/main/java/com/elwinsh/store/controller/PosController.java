package com.elwinsh.store.controller;

import com.elwinsh.store.dto.PosCheckoutRequest;
import com.elwinsh.store.dto.PosCheckoutResponse;
import com.elwinsh.store.entity.Branch;
import com.elwinsh.store.entity.Sale;
import com.elwinsh.store.security.CustomUserDetails;
import com.elwinsh.store.service.PosService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Serves the POS Sales Terminal (`/pos`), printable receipts (`/pos/receipt/{invoiceNumber}`),
 * branch sales history (`/pos/sales`), and two JSON endpoints (`/pos/api/**`) consumed by the POS
 * cart JS.
 *
 * <p>Access is protected by SecurityConfig: only CASHIER, MANAGER, and OWNER can reach `/pos/**`
 * (TECHNICIAN receives 403 here and works inside `/pos/repairs/**`).
 */
@Controller
@RequestMapping("/pos")
public class PosController {

    private final PosService posService;

    public PosController(PosService posService) {
        this.posService = posService;
    }

    /**
     * Renders the main POS sales terminal pre-loaded with live stock for the operating branch.
     * `branchId` query param lets OWNER switch between all 3 branches; staff are locked to their
     * own branch.
     */
    @GetMapping
    public String posTerminal(
            @RequestParam(required = false) Long branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Long activeBranchId = posService.resolveOperatingBranchId(currentUser, branchId);
        Branch activeBranch = posService.getBranchById(activeBranchId);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("activeBranch", activeBranch);
        model.addAttribute("allBranches", posService.getAllBranches());
        model.addAttribute("inventoryList", posService.getBranchProducts(activeBranchId));
        model.addAttribute("taxRate", posService.getCurrentTaxRate());
        return "pos/index";
    }

    /**
     * Renders a printable invoice + registered warranty certificates after checkout. Enforces
     * branch isolation: non-OWNER staff cannot open receipts belonging to another branch.
     */
    @GetMapping("/receipt/{invoiceNumber}")
    public String viewReceipt(
            @PathVariable String invoiceNumber,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Optional<Sale> saleOpt = posService.getReceiptByInvoice(invoiceNumber);
        if (saleOpt.isEmpty()) {
            return "redirect:/pos";
        }

        Sale sale = saleOpt.get();
        if (currentUser.getBranchId() != null
                && !currentUser.getBranchId().equals(sale.getBranch().getId())) {
            return "redirect:/access-denied";
        }

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("sale", sale);
        model.addAttribute("warranties", posService.getWarrantiesForSale(sale.getId()));
        model.addAttribute("footerEn", posService.getReceiptFooterEn());
        model.addAttribute("footerAr", posService.getReceiptFooterAr());
        return "pos/receipt";
    }

    /**
     * Displays recent POS receipts for the operating branch so cashiers/managers can reprint any
     * invoice.
     */
    @GetMapping("/sales")
    public String salesHistory(
            @RequestParam(required = false) Long branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Long activeBranchId = posService.resolveOperatingBranchId(currentUser, branchId);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("activeBranch", posService.getBranchById(activeBranchId));
        model.addAttribute("allBranches", posService.getAllBranches());
        model.addAttribute("sales", posService.getRecentSalesByBranch(activeBranchId));
        return "pos/sales-history";
    }

    /**
     * JSON Checkout API called via `fetch('/pos/api/checkout', { method: 'POST', ... })`.
     *
     * <p>`@ResponseBody` tells Spring to serialize the returned `PosCheckoutResponse` object
     * directly as JSON instead of looking for a Thymeleaf HTML template. `@RequestBody` parses the
     * incoming JSON payload into `PosCheckoutRequest`.
     */
    @PostMapping("/api/checkout")
    @ResponseBody
    public ResponseEntity<PosCheckoutResponse> processCheckout(
            @RequestBody PosCheckoutRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        try {
            Sale savedSale = posService.checkout(request, currentUser);
            return ResponseEntity.ok(PosCheckoutResponse.ok(savedSale.getInvoiceNumber()));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            // Return HTTP 400 with a clean JSON error message so the POS screen alerts the cashier
            // gracefully
            return ResponseEntity.badRequest().body(PosCheckoutResponse.error(ex.getMessage()));
        }
    }

    /**
     * Lightweight JSON customer autocomplete endpoint used when a cashier types a phone number or
     * name. Returns simple maps (instead of raw JPA entities) so serialization is clean and
     * explicit.
     */
    @GetMapping("/api/customers/search")
    @ResponseBody
    public List<Map<String, String>> searchCustomers(@RequestParam String q) {
        return posService.searchCustomers(q).stream()
                .limit(6)
                .map(c ->
                        Map.of(
                                "fullName", c.getFullName(),
                                "phone", c.getPhone(),
                                "email", c.getEmail() != null ? c.getEmail() : ""))
                .toList();
    }
}

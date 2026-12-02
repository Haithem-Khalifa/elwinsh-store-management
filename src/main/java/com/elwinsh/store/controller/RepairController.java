package com.elwinsh.store.controller;

import com.elwinsh.store.dto.RepairCreateRequest;
import com.elwinsh.store.dto.RepairUpdateRequest;
import com.elwinsh.store.entity.Branch;
import com.elwinsh.store.entity.RepairTicket;
import com.elwinsh.store.entity.Warranty;
import com.elwinsh.store.entity.enums.PaymentMethod;
import com.elwinsh.store.entity.enums.RepairStatus;
import com.elwinsh.store.security.CustomUserDetails;
import com.elwinsh.store.service.RepairService;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Serves the internal Repair Desk (`/pos/repairs/**`) for CASHIER, TECHNICIAN, MANAGER, and OWNER.
 *
 * <p>Notice we place both `/api/warranty-lookup` and `/api/customers/search` UNDER
 * `/pos/repairs/api/**` instead of `/pos/api/**`: in SecurityConfig, `/pos/**` blocks TECHNICIAN,
 * whereas `/pos/repairs/**` permits TECHNICIAN too. Putting repair AJAX endpoints under
 * `/pos/repairs/api/**` ensures technicians never hit a 403 when searching customers or scanning
 * warranty serial numbers.
 */
@Controller
@RequestMapping("/pos/repairs")
public class RepairController {

    private static final DateTimeFormatter DISPLAY_DATE_FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy");

    // Statuses editable on the workbench form (COMPLETED & CANCELLED have dedicated action buttons)
    private static final List<RepairStatus> WORKBENCH_STATUSES =
            List.of(
                    RepairStatus.RECEIVED,
                    RepairStatus.DIAGNOSING,
                    RepairStatus.IN_REPAIR,
                    RepairStatus.READY_FOR_PICKUP);

    private final RepairService repairService;

    public RepairController(RepairService repairService) {
        this.repairService = repairService;
    }

    /**
     * Repair Queue Dashboard: lists tickets for the operating branch with tab filters (`active`,
     * `ready`, `closed`, `all`).
     */
    @GetMapping
    public String repairQueue(
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false, defaultValue = "active") String filter,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Long activeBranchId = repairService.resolveOperatingBranchId(currentUser, branchId);
        Branch activeBranch = repairService.getBranchById(activeBranchId);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("activeBranch", activeBranch);
        model.addAttribute("allBranches", repairService.getAllBranches());
        model.addAttribute("tickets", repairService.getBranchTickets(activeBranchId, filter));
        model.addAttribute("activeFilter", filter);
        return "pos/repairs/list";
    }

    /** Renders the New Repair Ticket intake form. */
    @GetMapping("/new")
    public String newTicketForm(
            @RequestParam(required = false) Long branchId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Long activeBranchId = repairService.resolveOperatingBranchId(currentUser, branchId);
        Branch activeBranch = repairService.getBranchById(activeBranchId);

        RepairCreateRequest form = new RepairCreateRequest();
        form.setBranchId(activeBranchId);

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("activeBranch", activeBranch);
        model.addAttribute("allBranches", repairService.getAllBranches());
        model.addAttribute("repairForm", form);
        return "pos/repairs/new";
    }

    /**
     * Processes the intake form using the Post/Redirect/Get (PRG) pattern: Redirecting after POST
     * ensures refreshing the browser never creates a duplicate ticket.
     * `RedirectAttributes.addFlashAttribute(...)` stores a one-time alert message across the
     * redirect.
     */
    @PostMapping("/new")
    public String createTicket(
            @ModelAttribute("repairForm") RepairCreateRequest repairForm,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            RedirectAttributes redirectAttributes) {
        try {
            RepairTicket created = repairService.createTicket(repairForm, currentUser);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Repair ticket "
                            + created.getTrackingCode()
                            + " created! You can print the customer claim slip below.");
            return "redirect:/pos/repairs/" + created.getId();
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/pos/repairs/new"
                    + (repairForm.getBranchId() != null
                            ? "?branchId=" + repairForm.getBranchId()
                            : "");
        }
    }

    /**
     * Ticket Workbench & Printable Claim Slip (`/pos/repairs/{id}`). Enforces branch isolation:
     * non-OWNER staff cannot open tickets belonging to another branch.
     */
    @GetMapping("/{id}")
    public String ticketDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Optional<RepairTicket> ticketOpt = repairService.getTicketById(id);
        if (ticketOpt.isEmpty()) {
            return "redirect:/pos/repairs";
        }

        RepairTicket ticket = ticketOpt.get();
        if (currentUser.getBranchId() != null
                && !currentUser.getBranchId().equals(ticket.getBranch().getId())) {
            return "redirect:/access-denied";
        }

        model.addAttribute("currentUser", currentUser);
        model.addAttribute("ticket", ticket);
        model.addAttribute(
                "technicians", repairService.getBranchTechnicians(ticket.getBranch().getId()));
        model.addAttribute("workbenchStatuses", WORKBENCH_STATUSES);
        model.addAttribute("paymentMethods", PaymentMethod.values());
        return "pos/repairs/detail";
    }

    /**
     * Updates repair status, assigned technician, serial/warranty verification, fee, and warranty
     * discount.
     */
    @PostMapping("/{id}/update")
    public String updateTicket(
            @PathVariable Long id,
            @ModelAttribute RepairUpdateRequest updateRequest,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            RedirectAttributes redirectAttributes) {
        try {
            repairService.updateTicket(id, updateRequest, currentUser);
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Repair ticket updated successfully.");
        } catch (SecurityException ex) {
            return "redirect:/access-denied";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/pos/repairs/" + id;
    }

    /**
     * Final pickup handover: records payment method, sets status to COMPLETED, and stamps
     * completedAt.
     */
    @PostMapping("/{id}/complete")
    public String completeHandover(
            @PathVariable Long id,
            @RequestParam(required = false) PaymentMethod paymentMethod,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            RedirectAttributes redirectAttributes) {
        try {
            repairService.completeHandover(id, paymentMethod, currentUser);
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Handover complete! Repair ticket is now marked COMPLETED.");
        } catch (SecurityException ex) {
            return "redirect:/access-denied";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/pos/repairs/" + id;
    }

    /** Cancels an open repair ticket (e.g., if customer declines the quote). */
    @PostMapping("/{id}/cancel")
    public String cancelTicket(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            RedirectAttributes redirectAttributes) {
        try {
            repairService.cancelTicket(id, currentUser);
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Repair ticket has been cancelled.");
        } catch (SecurityException ex) {
            return "redirect:/access-denied";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/pos/repairs/" + id;
    }

    /**
     * AJAX Barcode/Serial Warranty Verification API (`GET
     * /pos/repairs/api/warranty-lookup?serial=...`). Returns structured JSON with full customer &
     * device details so `repairs.js` can auto-fill the intake form (leaving only the issue
     * description to type).
     */
    @GetMapping("/api/warranty-lookup")
    @ResponseBody
    public Map<String, Object> lookupWarranty(@RequestParam String serial) {
        String cleanSerial = (serial != null) ? serial.trim() : "";
        Optional<Warranty> warrantyOpt = repairService.lookupWarrantyBySerial(cleanSerial);
        Map<String, Object> result = new LinkedHashMap<>();

        if (warrantyOpt.isEmpty()) {
            result.put("found", false);
            result.put("valid", false);
            result.put("message", "No El Winsh warranty found for serial: " + cleanSerial);
            return result;
        }

        Warranty w = warrantyOpt.get();
        boolean valid = w.isCurrentlyValid();
        result.put("found", true);
        result.put("valid", valid);
        result.put("serialNumber", w.getSerialNumber());
        result.put("productName", w.getProduct().getNameEn());
        result.put("customerName", w.getCustomer().getFullName());
        result.put("customerPhone", w.getCustomer().getPhone());
        result.put(
                "customerEmail",
                w.getCustomer().getEmail() != null ? w.getCustomer().getEmail() : "");
        result.put("endDate", w.getEndDate().format(DISPLAY_DATE_FMT));
        result.put(
                "status",
                valid ? "ACTIVE" : (w.getStatus().name().equals("VOID") ? "VOID" : "EXPIRED"));
        result.put(
                "message",
                valid
                        ? "Active El Winsh warranty valid until "
                                + w.getEndDate().format(DISPLAY_DATE_FMT)
                        : "Warranty found, but it is no longer valid (expired/voided on "
                                + w.getEndDate().format(DISPLAY_DATE_FMT)
                                + ").");
        return result;
    }

    /**
     * AJAX Customer Search API under `/pos/repairs/api/**` so both CASHIER and TECHNICIAN can
     * autocomplete returning customers on the New Repair Ticket form.
     */
    @GetMapping("/api/customers/search")
    @ResponseBody
    public List<Map<String, String>> searchCustomers(@RequestParam String q) {
        return repairService.searchCustomers(q).stream()
                .limit(6)
                .map(c ->
                        Map.of(
                                "fullName", c.getFullName(),
                                "phone", c.getPhone(),
                                "email", c.getEmail() != null ? c.getEmail() : ""))
                .toList();
    }
}

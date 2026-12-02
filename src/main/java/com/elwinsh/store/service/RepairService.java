package com.elwinsh.store.service;

import com.elwinsh.store.dto.RepairCreateRequest;
import com.elwinsh.store.dto.RepairUpdateRequest;
import com.elwinsh.store.entity.*;
import com.elwinsh.store.entity.enums.PaymentMethod;
import com.elwinsh.store.entity.enums.RepairStatus;
import com.elwinsh.store.entity.enums.Role;
import com.elwinsh.store.repository.*;
import com.elwinsh.store.security.CustomUserDetails;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Business logic for the internal Repair Desk (`/pos/repairs/**`).
 *
 * <p>Key responsibilities: 1. Enforces branch isolation so staff only view/modify repair tickets in
 * their assigned branch. 2. Generates unique customer-facing tracking codes (`RPR-YYYY-B1-XXXX`)
 * linked to `/store/track-repair`. 3. Verifies device serial/IMEI numbers against the `warranties`
 * table before allowing warranty discounts. 4. Manages ticket lifecycle transitions through final
 * payment collection & handover (`COMPLETED`).
 */
@Service
public class RepairService {

    // Statuses representing tickets still actively open on the repair workbench
    private static final List<RepairStatus> ACTIVE_STATUSES =
            List.of(
                    RepairStatus.RECEIVED,
                    RepairStatus.DIAGNOSING,
                    RepairStatus.IN_REPAIR,
                    RepairStatus.READY_FOR_PICKUP);

    private final RepairTicketRepository repairTicketRepository;
    private final BranchRepository branchRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final WarrantyRepository warrantyRepository;

    public RepairService(
            RepairTicketRepository repairTicketRepository,
            BranchRepository branchRepository,
            CustomerRepository customerRepository,
            UserRepository userRepository,
            WarrantyRepository warrantyRepository) {
        this.repairTicketRepository = repairTicketRepository;
        this.branchRepository = branchRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.warrantyRepository = warrantyRepository;
    }

    /**
     * Same branch isolation guard as PosService: Non-OWNER staff are always locked to their
     * session's `branchId`; OWNER can switch between branches.
     */
    @Transactional(readOnly = true)
    public Long resolveOperatingBranchId(CustomUserDetails currentUser, Long requestedBranchId) {
        if (currentUser.getBranchId() != null) {
            return currentUser.getBranchId();
        }
        if (requestedBranchId != null && branchRepository.existsById(requestedBranchId)) {
            return requestedBranchId;
        }
        return branchRepository.findAllByOrderByIdAsc().stream()
                .findFirst()
                .map(Branch::getId)
                .orElseThrow(
                        () -> new IllegalStateException("No branches configured in database."));
    }

    @Transactional(readOnly = true)
    public List<Branch> getAllBranches() {
        return branchRepository.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public Branch getBranchById(Long branchId) {
        return branchRepository
                .findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Branch not found: " + branchId));
    }

    /**
     * Fetches a branch's repair queue filtered by tab: - "active" (default): RECEIVED, DIAGNOSING,
     * IN_REPAIR, READY_FOR_PICKUP - "ready": READY_FOR_PICKUP only (waiting for customer
     * collection) - "closed": COMPLETED and CANCELLED - "all": complete history
     */
    @Transactional(readOnly = true)
    public List<RepairTicket> getBranchTickets(Long branchId, String filter) {
        String mode =
                (filter != null && !filter.isBlank()) ? filter.trim().toLowerCase() : "active";

        return switch (mode) {
            case "ready" ->
                    repairTicketRepository.findByBranchIdAndStatusIn(
                            branchId, List.of(RepairStatus.READY_FOR_PICKUP));
            case "closed" ->
                    repairTicketRepository.findByBranchIdAndStatusIn(
                            branchId, List.of(RepairStatus.COMPLETED, RepairStatus.CANCELLED));
            case "all" -> repairTicketRepository.findByBranchIdWithDetails(branchId);
            default -> repairTicketRepository.findByBranchIdAndStatusIn(branchId, ACTIVE_STATUSES);
        };
    }

    @Transactional(readOnly = true)
    public Optional<RepairTicket> getTicketById(Long ticketId) {
        return repairTicketRepository.findByIdWithDetails(ticketId);
    }

    /**
     * Returns active technicians assigned to the given branch so tickets can be assigned cleanly.
     */
    @Transactional(readOnly = true)
    public List<User> getBranchTechnicians(Long branchId) {
        return userRepository.findByBranchIdAndRoleAndActiveTrue(branchId, Role.TECHNICIAN);
    }

    /** Live warranty lookup used by the technician's barcode/serial verification box. */
    @Transactional(readOnly = true)
    public Optional<Warranty> lookupWarrantyBySerial(String rawSerial) {
        if (rawSerial == null || rawSerial.isBlank()) {
            return Optional.empty();
        }
        return warrantyRepository.findBySerialNumberWithDetails(rawSerial.trim());
    }

    @Transactional(readOnly = true)
    public List<Customer> searchCustomers(String query) {
        if (query == null || query.isBlank()) {
            return Collections.emptyList();
        }
        String trimmed = query.trim();
        return customerRepository.findByFullNameContainingIgnoreCaseOrPhoneContaining(
                trimmed, trimmed);
    }

    /**
     * Intake step: creates a new repair ticket in `RECEIVED` status. - Upserts the customer by
     * phone number (every repair requires a contact phone). - If a serial/IMEI is scanned at intake
     * and matches an ACTIVE El Winsh warranty, it links the warranty automatically right away. - If
     * created by a `TECHNICIAN`, auto-assigns them to the ticket; if created by a `CASHIER`, leaves
     * `technician = null` until a technician picks it up.
     */
    @Transactional
    public RepairTicket createTicket(RepairCreateRequest req, CustomUserDetails currentUser) {
        if (req == null) {
            throw new IllegalArgumentException("Repair request cannot be empty.");
        }

        String phone = trimToEmpty(req.getCustomerPhone());
        String name = trimToEmpty(req.getCustomerName());
        String email = trimToNull(req.getCustomerEmail());
        String deviceModel = trimToEmpty(req.getDeviceModel());
        String serial = trimToNull(req.getSerialNumber());
        String issue = trimToEmpty(req.getIssueDescription());

        if (phone.isEmpty()) {
            throw new IllegalArgumentException(
                    "Customer phone number is required to open a repair ticket.");
        }
        if (deviceModel.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please enter the device model (e.g., Samsung Galaxy A55).");
        }
        if (issue.isEmpty()) {
            throw new IllegalArgumentException("Please describe the reported device issue.");
        }

        Long branchId = resolveOperatingBranchId(currentUser, req.getBranchId());
        Branch branch = getBranchById(branchId);

        // Reuse existing customer by phone or register a new one
        Customer customer =
                customerRepository
                        .findByPhone(phone)
                        .orElseGet(() -> {
                            if (name.isEmpty()) {
                                throw new IllegalArgumentException(
                                        "Please enter the customer's full name for new phone: "
                                                + phone);
                            }
                            Customer c = new Customer();
                            c.setFullName(name);
                            c.setPhone(phone);
                            c.setEmail(email);
                            return customerRepository.save(c);
                        });

        RepairTicket ticket = new RepairTicket();
        ticket.setTrackingCode(generateUniqueTrackingCode(branchId));
        ticket.setBranch(branch);
        ticket.setCustomer(customer);
        ticket.setDeviceModel(deviceModel);
        ticket.setSerialNumber(serial);
        ticket.setIssueDescription(issue);
        ticket.setStatus(RepairStatus.RECEIVED);

        // Auto-assign if a Technician opened the ticket directly at the repair bench
        if (currentUser.getRole() == Role.TECHNICIAN) {
            userRepository.findById(currentUser.getId()).ifPresent(ticket::setTechnician);
        }

        // Auto-link active warranty if a valid El Winsh serial/IMEI was provided at intake
        if (serial != null) {
            warrantyRepository
                    .findBySerialNumberWithDetails(serial)
                    .filter(Warranty::isCurrentlyValid)
                    .ifPresent(ticket::setWarranty);
        }

        ticket.recalculateFinalAmount();
        return repairTicketRepository.save(ticket);
    }

    /**
     * Workbench update step: updates diagnosis notes, assigned technician, serial/warranty
     * verification, status (`RECEIVED` -> `DIAGNOSING` -> `IN_REPAIR` -> `READY_FOR_PICKUP`),
     * repair fee, and warranty discount.
     *
     * <p>Business guardrails enforced server-side: 1. Closed tickets (`COMPLETED` / `CANCELLED`)
     * cannot be edited. 2. `COMPLETED` must go through `completeHandover(...)` so payment method &
     * `completedAt` are recorded properly. 3. A positive `warrantyDiscount` is ONLY allowed when a
     * verified, currently valid El Winsh warranty is linked.
     */
    @Transactional
    public RepairTicket updateTicket(
            Long ticketId, RepairUpdateRequest req, CustomUserDetails currentUser) {
        RepairTicket ticket = loadAuthorizedTicket(ticketId, currentUser);

        if (ticket.getStatus() == RepairStatus.COMPLETED
                || ticket.getStatus() == RepairStatus.CANCELLED) {
            throw new IllegalArgumentException(
                    "Closed repair tickets (" + ticket.getStatus() + ") cannot be modified.");
        }

        // Prevent bypassing the dedicated completion/payment handover action
        if (req.getStatus() == RepairStatus.COMPLETED) {
            throw new IllegalArgumentException(
                    "Use the 'Complete & Handover' panel below to collect payment and close this"
                            + " ticket.");
        }

        if (req.getStatus() != null) {
            ticket.setStatus(req.getStatus());
        }

        String cleanIssue = trimToEmpty(req.getIssueDescription());
        if (!cleanIssue.isEmpty()) {
            ticket.setIssueDescription(cleanIssue);
        }

        // Assign technician: use explicit dropdown choice, or auto-claim if a TECHNICIAN updates an
        // unassigned ticket
        if (req.getTechnicianId() != null) {
            User tech =
                    userRepository
                            .findById(req.getTechnicianId())
                            .orElseThrow(() ->
                                    new IllegalArgumentException("Selected technician not found."));
            ticket.setTechnician(tech);
        } else if (ticket.getTechnician() == null && currentUser.getRole() == Role.TECHNICIAN) {
            userRepository.findById(currentUser.getId()).ifPresent(ticket::setTechnician);
        }

        // Update serial number & re-verify warranty coverage automatically
        String newSerial = trimToNull(req.getSerialNumber());
        ticket.setSerialNumber(newSerial);
        if (newSerial != null) {
            Warranty matched =
                    warrantyRepository
                            .findBySerialNumberWithDetails(newSerial)
                            .filter(Warranty::isCurrentlyValid)
                            .orElse(null);
            ticket.setWarranty(matched);
        } else {
            ticket.setWarranty(null);
        }

        // Validate repair fee (exact BigDecimal math, never negative)
        BigDecimal fee =
                (req.getRepairFee() != null)
                        ? req.getRepairFee().setScale(2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;

        if (fee.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Repair fee cannot be negative.");
        }

        boolean hasValidWarranty =
                ticket.getWarranty() != null && ticket.getWarranty().isCurrentlyValid();
        BigDecimal discount;

        if (req.isFullWarrantyCoverage()) {
            // 100% warranty coverage: automatically covers the full repair fee (Final Due = 0.00
            // EGP)
            if (!hasValidWarranty) {
                throw new IllegalArgumentException(
                        "Cannot enable 100% warranty coverage without a verified active El Winsh"
                            + " warranty serial number.");
            }
            discount = fee;
        } else {
            // Standard or partial coverage: validate custom discount
            discount =
                    (req.getWarrantyDiscount() != null)
                            ? req.getWarrantyDiscount().setScale(2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;

            if (discount.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Warranty discount cannot be negative.");
            }
            if (discount.compareTo(BigDecimal.ZERO) > 0 && !hasValidWarranty) {
                throw new IllegalArgumentException(
                        "Cannot apply a warranty discount without a verified active El Winsh"
                            + " warranty serial number.");
            }
            // Cap custom discount at the repair fee so discount never exceeds fee
            if (discount.compareTo(fee) > 0) {
                discount = fee;
            }
        }

        ticket.setRepairFee(fee);
        ticket.setWarrantyDiscount(discount);
        ticket.recalculateFinalAmount();

        return repairTicketRepository.save(ticket);
    }

    /**
     * Final handover step: collects payment method (when finalAmount > 0), marks ticket
     * `COMPLETED`, and stamps `completedAt`. Once completed, the public tracker
     * (`/store/track-repair`) immediately moves all 5 stages to green.
     */
    @Transactional
    public RepairTicket completeHandover(
            Long ticketId, PaymentMethod paymentMethod, CustomUserDetails currentUser) {
        RepairTicket ticket = loadAuthorizedTicket(ticketId, currentUser);

        if (ticket.getStatus() == RepairStatus.COMPLETED) {
            throw new IllegalArgumentException("This repair ticket is already completed.");
        }
        if (ticket.getStatus() == RepairStatus.CANCELLED) {
            throw new IllegalArgumentException("Cancelled tickets cannot be completed.");
        }

        // Require a payment method whenever the customer owes money; allow null if 100% covered by
        // warranty (0.00 EGP)
        if (ticket.getFinalAmount().compareTo(BigDecimal.ZERO) > 0 && paymentMethod == null) {
            throw new IllegalArgumentException(
                    "Please select a payment method to collect "
                            + ticket.getFinalAmount()
                            + " EGP.");
        }

        ticket.setPaymentMethod(paymentMethod);
        ticket.setStatus(RepairStatus.COMPLETED);
        ticket.setCompletedAt(LocalDateTime.now());
        return repairTicketRepository.save(ticket);
    }

    /** Cancels an open repair ticket (e.g., customer declined the repair quote). */
    @Transactional
    public RepairTicket cancelTicket(Long ticketId, CustomUserDetails currentUser) {
        RepairTicket ticket = loadAuthorizedTicket(ticketId, currentUser);

        if (ticket.getStatus() == RepairStatus.COMPLETED) {
            throw new IllegalArgumentException("Completed tickets cannot be cancelled.");
        }

        ticket.setStatus(RepairStatus.CANCELLED);
        return repairTicketRepository.save(ticket);
    }

    /**
     * Loads a ticket and enforces server-side branch isolation. Throws SecurityException if a
     * non-OWNER staff member tries to modify a ticket from another branch.
     */
    private RepairTicket loadAuthorizedTicket(Long ticketId, CustomUserDetails currentUser) {
        RepairTicket ticket =
                repairTicketRepository
                        .findByIdWithDetails(ticketId)
                        .orElseThrow(
                                () -> new IllegalArgumentException("Repair ticket not found."));

        if (currentUser.getBranchId() != null
                && !currentUser.getBranchId().equals(ticket.getBranch().getId())) {
            throw new SecurityException(
                    "Access denied: this repair ticket belongs to another branch.");
        }
        return ticket;
    }

    // Readable, unique tracking code format: e.g. RPR-2026-B1-4F8C
    private String generateUniqueTrackingCode(Long branchId) {
        String code;
        do {
            String randomPart =
                    UUID.randomUUID().toString().replace("-", "").substring(0, 4).toUpperCase();
            code = "RPR-" + LocalDate.now().getYear() + "-B" + branchId + "-" + randomPart;
        } while (repairTicketRepository.existsByTrackingCode(code));
        return code;
    }

    private String trimToEmpty(String value) {
        return (value != null) ? value.trim() : "";
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}

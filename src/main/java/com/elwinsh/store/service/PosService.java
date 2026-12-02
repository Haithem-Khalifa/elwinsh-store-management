package com.elwinsh.store.service;

import com.elwinsh.store.dto.PosCartItemRequest;
import com.elwinsh.store.dto.PosCheckoutRequest;
import com.elwinsh.store.entity.*;
import com.elwinsh.store.entity.enums.WarrantyStatus;
import com.elwinsh.store.repository.*;
import com.elwinsh.store.security.CustomUserDetails;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Core Point-of-Sale business logic: - Enforces branch isolation (staff only sell from their
 * assigned branch; OWNER can choose). - Runs checkout inside a single ACID database transaction
 * (`@Transactional`). - Deducts branch stock, refreshes `last_sold_at`, freezes historical price &
 * tax snapshots, upserts returning customers, and auto-registers warranties for serialized devices.
 */
@Service
public class PosService {

    private static final DateTimeFormatter INVOICE_DATE_FMT =
            DateTimeFormatter.ofPattern("yyyyMMdd");

    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final BranchInventoryRepository inventoryRepository;
    private final CustomerRepository customerRepository;
    private final SaleRepository saleRepository;
    private final WarrantyRepository warrantyRepository;
    private final StoreSettingRepository settingRepository;

    public PosService(
            BranchRepository branchRepository,
            UserRepository userRepository,
            BranchInventoryRepository inventoryRepository,
            CustomerRepository customerRepository,
            SaleRepository saleRepository,
            WarrantyRepository warrantyRepository,
            StoreSettingRepository settingRepository) {
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.inventoryRepository = inventoryRepository;
        this.customerRepository = customerRepository;
        this.saleRepository = saleRepository;
        this.warrantyRepository = warrantyRepository;
        this.settingRepository = settingRepository;
    }

    /**
     * Server-side branch isolation rule: - CASHIER / MANAGER / TECHNICIAN have a non-null
     * `branchId` inside their session: we ALWAYS return their assigned branch and ignore whatever
     * `requestedBranchId` came from the URL/body. - OWNER has `branchId == null`: they may pass
     * `?branchId=2` to operate any branch (defaulting to Branch 1).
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

    @Transactional(readOnly = true)
    public List<BranchInventory> getBranchProducts(Long branchId) {
        return inventoryRepository.findActiveByBranchId(branchId);
    }

    /**
     * Reads `tax_rate` from `store_settings` so the Owner can change VAT live from the Dashboard
     * without editing Java code or restarting the server.
     */
    @Transactional(readOnly = true)
    public BigDecimal getCurrentTaxRate() {
        return settingRepository
                .findById("tax_rate")
                .map(StoreSetting::getSettingValue)
                .map(val -> {
                    try {
                        return new BigDecimal(val.trim());
                    } catch (NumberFormatException e) {
                        return BigDecimal.ZERO;
                    }
                })
                .orElse(BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public String getReceiptFooterEn() {
        return settingRepository
                .findById("receipt_footer_en")
                .map(StoreSetting::getSettingValue)
                .orElse("Thank you for shopping at El Winsh!");
    }

    @Transactional(readOnly = true)
    public String getReceiptFooterAr() {
        return settingRepository
                .findById("receipt_footer_ar")
                .map(StoreSetting::getSettingValue)
                .orElse("شكراً لتسوقكم من الونش!");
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

    @Transactional(readOnly = true)
    public List<Sale> getRecentSalesByBranch(Long branchId) {
        return saleRepository.findByBranchIdWithDetails(branchId);
    }

    @Transactional(readOnly = true)
    public Optional<Sale> getReceiptByInvoice(String invoiceNumber) {
        return saleRepository.findByInvoiceNumberWithDetails(invoiceNumber);
    }

    @Transactional(readOnly = true)
    public List<Warranty> getWarrantiesForSale(Long saleId) {
        return warrantyRepository.findBySaleIdWithProduct(saleId);
    }

    /**
     * Executes a full POS checkout inside ONE atomic database transaction (`@Transactional`).
     *
     * <p>WHY `@Transactional` IS CRITICAL HERE: Checkout touches up to 5 tables (`customers`,
     * `branch_inventory`, `sales`, `sale_items`, `warranties`). If ANY validation fails mid-way
     * (for example, item #3 is out of stock or a serial number already exists), throwing an
     * unchecked exception (`IllegalArgumentException`) causes Spring to ROLL BACK every prior SQL
     * change automatically — stock is never partially deducted and orphan receipts are never
     * created.
     */
    @Transactional
    public Sale checkout(PosCheckoutRequest request, CustomUserDetails currentUser) {
        // 1. Basic request validation
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException(
                    "Cart is empty. Add at least one product before checkout.");
        }
        if (request.getPaymentMethod() == null) {
            throw new IllegalArgumentException("Please select a payment method.");
        }

        Long branchId = resolveOperatingBranchId(currentUser, request.getBranchId());
        Branch branch = getBranchById(branchId);
        User cashier =
                userRepository
                        .findById(currentUser.getId())
                        .orElseThrow(() ->
                                new IllegalStateException("Logged-in staff account not found."));

        // 2. Check whether any line item includes warranty serial numbers
        boolean hasAnySerial =
                request.getItems().stream()
                        .anyMatch(item -> extractCleanSerials(item.getSerialNumbers()).size() > 0);

        // Upsert customer (optional for quick walk-in accessory sales, mandatory if registering
        // warranties)
        Customer customer =
                resolveOrCreateCustomer(
                        request.getCustomerName(),
                        request.getCustomerPhone(),
                        request.getCustomerEmail(),
                        hasAnySerial);

        // 3. Prepare the Sale receipt header
        Sale sale = new Sale();
        sale.setInvoiceNumber(generateInvoiceNumber(branchId));
        sale.setBranch(branch);
        sale.setCashier(cashier);
        sale.setCustomer(customer);
        sale.setPaymentMethod(request.getPaymentMethod());
        sale.setSynced(true);

        BigDecimal subtotal = BigDecimal.ZERO;
        LocalDateTime now = LocalDateTime.now();

        // Track serials seen inside THIS checkout so a cashier can't accidentally scan the same
        // IMEI twice
        Set<String> seenSerialsInCart = new HashSet<>();
        // Parallel list matching `sale.getItems()` by index so we can attach warranties after
        // SaleItems get DB IDs
        List<List<String>> serialsPerItemIndex = new ArrayList<>();

        // 4. Process each cart line: validate stock -> deduct stock -> add SaleItem snapshot
        for (PosCartItemRequest cartItem : request.getItems()) {
            if (cartItem.getProductId() == null || cartItem.getQuantity() <= 0) {
                throw new IllegalArgumentException(
                        "Each cart item must have a valid product and quantity >= 1.");
            }

            BranchInventory inv =
                    inventoryRepository
                            .findByBranchIdAndProductId(branchId, cartItem.getProductId())
                            .orElseThrow(() ->
                                    new IllegalArgumentException(
                                            "Product is not stocked at this branch."));

            Product product = inv.getProduct();
            if (!product.isActive()) {
                throw new IllegalArgumentException(
                        "Product is no longer active: " + product.getNameEn());
            }

            // Stock guard: never allow negative inventory
            if (inv.getQuantity() < cartItem.getQuantity()) {
                throw new IllegalArgumentException(
                        "Insufficient stock for "
                                + product.getNameEn()
                                + " (requested "
                                + cartItem.getQuantity()
                                + ", only "
                                + inv.getQuantity()
                                + " available).");
            }

            // Validate serial numbers (if any were entered for this line)
            List<String> cleanSerials = extractCleanSerials(cartItem.getSerialNumbers());
            if (!cleanSerials.isEmpty()) {
                if (product.getWarrantyMonths() <= 0) {
                    throw new IllegalArgumentException(
                            product.getNameEn()
                                    + " does not carry a warranty (0 months) and should not have a"
                                    + " serial number.");
                }
                if (cleanSerials.size() > cartItem.getQuantity()) {
                    throw new IllegalArgumentException(
                            "Too many serial numbers entered for "
                                    + product.getNameEn()
                                    + " (max "
                                    + cartItem.getQuantity()
                                    + ").");
                }
                for (String serial : cleanSerials) {
                    if (!seenSerialsInCart.add(serial)) {
                        throw new IllegalArgumentException(
                                "Duplicate serial number in cart: " + serial);
                    }
                    if (warrantyRepository.existsBySerialNumber(serial)) {
                        throw new IllegalArgumentException(
                                "Serial number is already registered in warranties: " + serial);
                    }
                }
            }

            // Deduct branch stock & stamp last_sold_at (resets slow-moving clock for Dashboard
            // analytics)
            inv.setQuantity(inv.getQuantity() - cartItem.getQuantity());
            inv.setLastSoldAt(now);
            inventoryRepository.save(inv);

            // Build SaleItem using authoritative DB price (historical snapshot)
            BigDecimal unitPrice = product.getPrice();
            BigDecimal lineTotal =
                    unitPrice
                            .multiply(BigDecimal.valueOf(cartItem.getQuantity()))
                            .setScale(2, RoundingMode.HALF_UP);

            SaleItem saleItem = new SaleItem();
            saleItem.setProduct(product);
            saleItem.setQuantity(cartItem.getQuantity());
            saleItem.setUnitPrice(unitPrice);
            saleItem.setLineTotal(lineTotal);

            // Uses Sale.addItem() helper to keep BOTH sides of the bidirectional relationship
            // synced
            sale.addItem(saleItem);
            serialsPerItemIndex.add(cleanSerials);

            subtotal = subtotal.add(lineTotal);
        }

        // 5. Freeze tax snapshot from `store_settings` using exact BigDecimal financial rounding
        // (HALF_UP)
        BigDecimal taxRate = getCurrentTaxRate();
        BigDecimal taxAmount =
                subtotal.multiply(taxRate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = subtotal.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        sale.setSubtotal(subtotal.setScale(2, RoundingMode.HALF_UP));
        sale.setTaxRateApplied(taxRate);
        sale.setTaxAmount(taxAmount);
        sale.setTotalAmount(totalAmount);

        // `saveAndFlush` executes INSERTs for `sales` and cascaded `sale_items` immediately so
        // every
        // `SaleItem` receives its MariaDB AUTO_INCREMENT `id` before we create `Warranty` foreign
        // keys to it.
        Sale savedSale = saleRepository.saveAndFlush(sale);

        // 6. Auto-register Warranty certificates for all serialized items
        LocalDate startDate = LocalDate.now();
        List<SaleItem> persistedItems = savedSale.getItems();

        for (int i = 0; i < persistedItems.size(); i++) {
            List<String> serials = serialsPerItemIndex.get(i);
            if (serials.isEmpty()) {
                continue;
            }
            SaleItem persistedItem = persistedItems.get(i);
            Product product = persistedItem.getProduct();
            LocalDate endDate = startDate.plusMonths(product.getWarrantyMonths());

            for (String serial : serials) {
                Warranty warranty = new Warranty();
                warranty.setSerialNumber(serial);
                warranty.setSaleItem(persistedItem);
                warranty.setCustomer(customer);
                warranty.setProduct(product);
                warranty.setStartDate(startDate);
                warranty.setEndDate(endDate);
                warranty.setStatus(WarrantyStatus.ACTIVE);
                warrantyRepository.save(warranty);
            }
        }

        return savedSale;
    }

    /**
     * Finds an existing customer by phone (avoiding duplicate rows) or creates a new Customer
     * record. Returns null for anonymous walk-in sales when no phone is provided and no warranty is
     * being registered.
     */
    private Customer resolveOrCreateCustomer(
            String rawName, String rawPhone, String rawEmail, boolean warrantyRequired) {
        String phone = (rawPhone != null) ? rawPhone.trim() : "";
        String name = (rawName != null) ? rawName.trim() : "";
        String email = (rawEmail != null && !rawEmail.isBlank()) ? rawEmail.trim() : null;

        if (phone.isEmpty()) {
            if (warrantyRequired) {
                throw new IllegalArgumentException(
                        "Customer name and phone number are required when registering device"
                            + " warranty serial numbers.");
            }
            return null;
        }

        Optional<Customer> existing = customerRepository.findByPhone(phone);
        if (existing.isPresent()) {
            Customer c = existing.get();
            // Fill in email if the customer previously didn't have one
            if (email != null && (c.getEmail() == null || c.getEmail().isBlank())) {
                c.setEmail(email);
                return customerRepository.save(c);
            }
            return c;
        }

        if (name.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please enter the customer's full name for new phone number: " + phone);
        }

        Customer created = new Customer();
        created.setFullName(name);
        created.setPhone(phone);
        created.setEmail(email);
        return customerRepository.save(created);
    }

    private List<String> extractCleanSerials(List<String> rawSerials) {
        if (rawSerials == null || rawSerials.isEmpty()) {
            return Collections.emptyList();
        }
        return rawSerials.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    // Readable, unique receipt number format: e.g. INV-20261202-B1-A7F3C1
    private String generateInvoiceNumber(Long branchId) {
        String datePart = LocalDate.now().format(INVOICE_DATE_FMT);
        String randomPart =
                UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "INV-" + datePart + "-B" + branchId + "-" + randomPart;
    }
}

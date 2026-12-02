package com.elwinsh.store.service;

import com.elwinsh.store.dto.*;
import com.elwinsh.store.entity.*;
import com.elwinsh.store.entity.enums.RepairStatus;
import com.elwinsh.store.entity.enums.Role;
import com.elwinsh.store.repository.*;
import com.elwinsh.store.security.CustomUserDetails;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Central business logic for the Management & Analytics Dashboard (`/dashboard/**` and
 * `/dashboard/owner/**`).
 *
 * <p>Security & Scope Architecture: - MANAGER (`currentUser.getBranchId() != null`): strictly
 * locked to their own branch across KPIs, inventory restocking, alerts, and staff
 * creation/deactivation. - OWNER (`currentUser.getBranchId() == null`): can view "All 3 Branches
 * Combined" (`branchId == null`) OR drill down into any single branch (`branchId == 1, 2, or 3`),
 * plus manage global `store_settings`.
 */
@Service
public class DashboardService {

    private static final List<RepairStatus> ACTIVE_REPAIR_STATUSES =
            List.of(
                    RepairStatus.RECEIVED,
                    RepairStatus.DIAGNOSING,
                    RepairStatus.IN_REPAIR,
                    RepairStatus.READY_FOR_PICKUP);

    private final BranchRepository branchRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final BranchInventoryRepository inventoryRepository;
    private final SaleRepository saleRepository;
    private final RepairTicketRepository repairTicketRepository;
    private final UserRepository userRepository;
    private final StoreSettingRepository settingRepository;
    private final PasswordEncoder passwordEncoder;

    public DashboardService(
            BranchRepository branchRepository,
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            BranchInventoryRepository inventoryRepository,
            SaleRepository saleRepository,
            RepairTicketRepository repairTicketRepository,
            UserRepository userRepository,
            StoreSettingRepository settingRepository,
            PasswordEncoder passwordEncoder) {
        this.branchRepository = branchRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.saleRepository = saleRepository;
        this.repairTicketRepository = repairTicketRepository;
        this.userRepository = userRepository;
        this.settingRepository = settingRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // =========================================================
    // 1. Scope & Lookup Helpers
    // =========================================================

    /**
     * Resolves which branch scope to query: - For MANAGER: ALWAYS returns their assigned branch ID
     * (ignores any URL tampering like `?branchId=2`). - For OWNER: returns `null` for "All
     * Branches", or the validated `requestedBranchId` if filtering one branch.
     */
    @Transactional(readOnly = true)
    public Long resolveBranchScope(CustomUserDetails currentUser, Long requestedBranchId) {
        if (currentUser.getBranchId() != null) {
            return currentUser.getBranchId();
        }
        if (requestedBranchId != null && branchRepository.existsById(requestedBranchId)) {
            return requestedBranchId;
        }
        return null; // OWNER viewing all 3 branches combined
    }

    @Transactional(readOnly = true)
    public List<Branch> getAllBranches() {
        return branchRepository.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public List<Category> getAllCategories() {
        return categoryRepository.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public String getScopeDisplayName(Long branchScopeId) {
        if (branchScopeId == null) {
            return "All 3 Branches (Combined)";
        }
        return branchRepository
                .findById(branchScopeId)
                .map(Branch::getNameEn)
                .orElse("Unknown Branch");
    }

    /**
     * Reads `slow_moving_days` from `store_settings` (defaulting to 30 days if missing/invalid).
     */
    @Transactional(readOnly = true)
    public int getSlowMovingDaysSetting() {
        return settingRepository
                .findById("slow_moving_days")
                .map(StoreSetting::getSettingValue)
                .map(val -> {
                    try {
                        int days = Integer.parseInt(val.trim());
                        return days > 0 ? days : 30;
                    } catch (NumberFormatException e) {
                        return 30;
                    }
                })
                .orElse(30);
    }

    // =========================================================
    // 2. Analytics & KPI Calculations
    // =========================================================

    /**
     * Computes all Overview KPIs for the chosen branch scope and date window (`today`, `7d`, `30d`,
     * `all`).
     */
    @Transactional(readOnly = true)
    public DashboardSummaryDto getSummary(Long branchScopeId, String period) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = resolvePeriodStart(period, now);

        // Fetch sales (with line items + products) and completed repairs in the selected window
        List<Sale> sales = saleRepository.findSalesWithItemsForAnalytics(branchScopeId, start, now);
        List<RepairTicket> completedRepairs =
                repairTicketRepository.findCompletedForAnalytics(
                        RepairStatus.COMPLETED, branchScopeId, start, now);

        BigDecimal salesRevenue =
                sales.stream().map(Sale::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal repairRevenue =
                completedRepairs.stream()
                        .map(RepairTicket::getFinalAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Estimated Gross Profit = sum((sold unitPrice - product costPrice) * qty) + repair service
        // fees.
        // Note: Repair spare parts cost is not tracked separately in our schema, so repair
        // finalAmount is counted as service margin.
        BigDecimal retailProfit =
                sales.stream()
                        .flatMap(sale -> sale.getItems().stream())
                        .map(item ->
                                item.getUnitPrice()
                                        .subtract(item.getProduct().getCostPrice())
                                        .multiply(BigDecimal.valueOf(item.getQuantity())))
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal estimatedProfit =
                retailProfit.add(repairRevenue).setScale(2, RoundingMode.HALF_UP);

        // Average Order Value (guarded against division by zero when no sales exist in the selected
        // period)
        BigDecimal avgOrderValue =
                sales.isEmpty()
                        ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                        : salesRevenue.divide(
                                BigDecimal.valueOf(sales.size()), 2, RoundingMode.HALF_UP);

        long activeRepairs =
                repairTicketRepository.countByStatusInAndOptionalBranch(
                        ACTIVE_REPAIR_STATUSES, branchScopeId);

        int slowMovingDays = getSlowMovingDaysSetting();
        int lowStockCount = getLowStockAlerts(branchScopeId).size();
        int slowMovingCount = getSlowMovingAlerts(branchScopeId, slowMovingDays).size();

        return new DashboardSummaryDto(
                salesRevenue.setScale(2, RoundingMode.HALF_UP),
                repairRevenue.setScale(2, RoundingMode.HALF_UP),
                estimatedProfit,
                avgOrderValue,
                sales.size(),
                completedRepairs.size(),
                activeRepairs,
                lowStockCount,
                slowMovingCount,
                slowMovingDays);
    }

    /**
     * Recent sales table shown at the bottom of the Overview Dashboard (capped to latest 10
     * orders).
     */
    @Transactional(readOnly = true)
    public List<Sale> getRecentSales(Long branchScopeId, String period) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = resolvePeriodStart(period, now);
        return saleRepository.findSalesWithItemsForAnalytics(branchScopeId, start, now).stream()
                .limit(10)
                .toList();
    }

    /**
     * Builds the Owner's side-by-side 3-branch performance comparison table in just 3 SQL queries
     * (grouping sales, completed repairs, and low-stock counts by branchId in O(n) memory).
     */
    @Transactional(readOnly = true)
    public List<BranchComparisonDto> getBranchComparisons(String period) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = resolvePeriodStart(period, now);

        List<Branch> branches = branchRepository.findAllByOrderByIdAsc();
        Map<Long, List<Sale>> salesByBranch =
                saleRepository.findSalesWithItemsForAnalytics(null, start, now).stream()
                        .collect(Collectors.groupingBy(s -> s.getBranch().getId()));

        Map<Long, List<RepairTicket>> repairsByBranch =
                repairTicketRepository
                        .findCompletedForAnalytics(RepairStatus.COMPLETED, null, start, now)
                        .stream()
                        .collect(Collectors.groupingBy(r -> r.getBranch().getId()));

        Map<Long, Long> lowStockByBranch =
                getLowStockAlerts(null).stream()
                        .collect(
                                Collectors.groupingBy(
                                        bi -> bi.getBranch().getId(), Collectors.counting()));

        List<BranchComparisonDto> rows = new ArrayList<>();
        for (Branch b : branches) {
            List<Sale> branchSales = salesByBranch.getOrDefault(b.getId(), Collections.emptyList());
            List<RepairTicket> branchRepairs =
                    repairsByBranch.getOrDefault(b.getId(), Collections.emptyList());

            BigDecimal sRev =
                    branchSales.stream()
                            .map(Sale::getTotalAmount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add)
                            .setScale(2, RoundingMode.HALF_UP);

            BigDecimal rRev =
                    branchRepairs.stream()
                            .map(RepairTicket::getFinalAmount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add)
                            .setScale(2, RoundingMode.HALF_UP);

            BigDecimal retailProfit =
                    branchSales.stream()
                            .flatMap(s -> s.getItems().stream())
                            .map(item ->
                                    item.getUnitPrice()
                                            .subtract(item.getProduct().getCostPrice())
                                            .multiply(BigDecimal.valueOf(item.getQuantity())))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal totalProfit = retailProfit.add(rRev).setScale(2, RoundingMode.HALF_UP);
            int lowCount = lowStockByBranch.getOrDefault(b.getId(), 0L).intValue();

            rows.add(
                    new BranchComparisonDto(
                            b.getId(),
                            b.getNameEn(),
                            branchSales.size(),
                            sRev,
                            rRev,
                            totalProfit,
                            lowCount));
        }
        return rows;
    }

    // =========================================================
    // 3. Inventory Restocking & Stock Alerts
    // =========================================================

    @Transactional(readOnly = true)
    public List<BranchInventory> getInventoryList(Long branchScopeId) {
        return inventoryRepository.findInventoryForManagement(branchScopeId);
    }

    /**
     * Low-stock alerts (`quantity <= reorderLevel`), filtered to active products only so
     * soft-deleted items never clutter manager alert panels.
     */
    @Transactional(readOnly = true)
    public List<BranchInventory> getLowStockAlerts(Long branchScopeId) {
        List<BranchInventory> raw =
                (branchScopeId == null)
                        ? inventoryRepository.findAllLowStock()
                        : inventoryRepository.findLowStockByBranch(branchScopeId);
        return raw.stream().filter(bi -> bi.getProduct().isActive()).toList();
    }

    /**
     * Slow-moving stock alerts: items sitting on shelves (`quantity > 0`) with no sales in the last
     * N days.
     */
    @Transactional(readOnly = true)
    public List<BranchInventory> getSlowMovingAlerts(Long branchScopeId, int days) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
        List<BranchInventory> raw =
                (branchScopeId == null)
                        ? inventoryRepository.findAllSlowMoving(cutoff)
                        : inventoryRepository.findSlowMovingByBranch(branchScopeId, cutoff);
        return raw.stream().filter(bi -> bi.getProduct().isActive()).toList();
    }

    /**
     * Updates a branch's stock quantity and low-stock alert threshold (`reorderLevel`). Enforces
     * server-side branch isolation so a Manager cannot restock another branch.
     */
    @Transactional
    public BranchInventory updateInventory(
            Long inventoryId, int quantity, int reorderLevel, CustomUserDetails currentUser) {
        if (quantity < 0 || reorderLevel < 0) {
            throw new IllegalArgumentException(
                    "Stock quantity and reorder level cannot be negative.");
        }

        BranchInventory inv =
                inventoryRepository
                        .findByIdWithBranchAndProduct(inventoryId)
                        .orElseThrow(
                                () -> new IllegalArgumentException("Inventory record not found."));

        if (currentUser.getBranchId() != null
                && !currentUser.getBranchId().equals(inv.getBranch().getId())) {
            throw new SecurityException(
                    "Access denied: you can only update inventory for your assigned branch.");
        }

        inv.setQuantity(quantity);
        inv.setReorderLevel(reorderLevel);
        return inventoryRepository.save(inv);
    }

    // =========================================================
    // 4. Master Product Catalog CRUD
    // =========================================================

    @Transactional(readOnly = true)
    public List<Product> getAllProductsForManagement() {
        return productRepository.findAllWithCategoryForManagement();
    }

    @Transactional(readOnly = true)
    public Optional<Product> getProductById(Long productId) {
        return productRepository.findByIdWithCategory(productId);
    }

    /**
     * Creates a new master catalog product AND automatically initializes a 0-stock
     * `BranchInventory` row for all 3 Zefta branches inside the same `@Transactional` boundary.
     *
     * <p>WHY AUTO-INITIALIZE `BranchInventory`: Without those 3 rows, the new product would be
     * invisible on the POS terminal and Inventory page until someone manually inserted rows into
     * `branch_inventory`.
     */
    @Transactional
    public Product createProduct(ProductFormDto form) {
        validateProductForm(form);
        String sku = form.getSku().trim().toUpperCase();

        if (productRepository.existsBySku(sku)) {
            throw new IllegalArgumentException("A product with SKU '" + sku + "' already exists.");
        }

        Category category =
                categoryRepository
                        .findById(form.getCategoryId())
                        .orElseThrow(
                                () -> new IllegalArgumentException("Selected category not found."));

        Product product = new Product();
        applyProductFields(product, form, sku, category);
        product.setActive(true);
        Product saved = productRepository.saveAndFlush(product);

        // Initialize inventory rows (quantity = 0, reorderLevel = 5) across all 3 branches
        for (Branch branch : branchRepository.findAllByOrderByIdAsc()) {
            BranchInventory inv = new BranchInventory();
            inv.setBranch(branch);
            inv.setProduct(saved);
            inv.setQuantity(0);
            inv.setReorderLevel(5);
            inventoryRepository.save(inv);
        }

        return saved;
    }

    @Transactional
    public Product updateProduct(Long productId, ProductFormDto form) {
        validateProductForm(form);
        Product product =
                productRepository
                        .findById(productId)
                        .orElseThrow(() -> new IllegalArgumentException("Product not found."));

        String sku = form.getSku().trim().toUpperCase();
        // Allow keeping the product's own SKU, but reject colliding with a DIFFERENT product's SKU
        productRepository
                .findBySku(sku)
                .filter(existing -> !existing.getId().equals(productId))
                .ifPresent(existing -> {
                    throw new IllegalArgumentException(
                            "SKU '" + sku + "' is already used by " + existing.getNameEn());
                });

        Category category =
                categoryRepository
                        .findById(form.getCategoryId())
                        .orElseThrow(
                                () -> new IllegalArgumentException("Selected category not found."));

        applyProductFields(product, form, sku, category);
        return productRepository.save(product);
    }

    /**
     * Soft-deletes or reactivates a product (`active = !active`). Never physically DELETEs from
     * MariaDB so historical `sale_items` and `warranties` foreign keys remain intact.
     */
    @Transactional
    public Product toggleProductActive(Long productId) {
        Product product =
                productRepository
                        .findById(productId)
                        .orElseThrow(() -> new IllegalArgumentException("Product not found."));
        product.setActive(!product.isActive());
        return productRepository.save(product);
    }

    private void validateProductForm(ProductFormDto form) {
        if (form == null) {
            throw new IllegalArgumentException("Product form cannot be empty.");
        }
        if (isBlank(form.getSku()) || isBlank(form.getNameEn()) || isBlank(form.getBrand())) {
            throw new IllegalArgumentException("SKU, English Name, and Brand are required.");
        }
        if (form.getCategoryId() == null) {
            throw new IllegalArgumentException("Please select a product category.");
        }
        if (form.getPrice() == null || form.getPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Selling price must be 0 or higher.");
        }
        if (form.getCostPrice() == null || form.getCostPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Cost price must be 0 or higher.");
        }
        if (form.getWarrantyMonths() < 0) {
            throw new IllegalArgumentException("Warranty duration cannot be negative.");
        }
    }

    private void applyProductFields(
            Product product, ProductFormDto form, String sku, Category category) {
        product.setSku(sku);
        product.setNameEn(form.getNameEn().trim());
        product.setNameAr(trimToNull(form.getNameAr()));
        product.setBrand(form.getBrand().trim());
        product.setCategory(category);
        product.setPrice(form.getPrice().setScale(2, RoundingMode.HALF_UP));
        product.setCostPrice(form.getCostPrice().setScale(2, RoundingMode.HALF_UP));
        product.setWarrantyMonths(form.getWarrantyMonths());
        product.setSpecsEn(trimToNull(form.getSpecsEn()));
        product.setSpecsAr(trimToNull(form.getSpecsAr()));
        product.setImageUrl(trimToNull(form.getImageUrl()));
    }

    // =========================================================
    // 5. Staff Management (Role-Aware & Branch-Isolated)
    // =========================================================

    @Transactional(readOnly = true)
    public List<User> getStaffList(CustomUserDetails currentUser, Long requestedBranchId) {
        Long scopeId = resolveBranchScope(currentUser, requestedBranchId);
        return (scopeId == null)
                ? userRepository.findAllWithBranch()
                : userRepository.findByBranchIdWithBranch(scopeId);
    }

    /**
     * Creates a new staff account with a BCrypt-hashed password.
     *
     * <p>Role Hierarchy Guardrails: - MANAGER: may ONLY create CASHIER or TECHNICIAN, strictly
     * locked to the Manager's own branch. - OWNER: may create any role (`OWNER` has branch = null;
     * all other roles require a valid branch).
     */
    @Transactional
    public User createStaff(StaffCreateRequest req, CustomUserDetails currentUser) {
        if (req == null
                || isBlank(req.getUsername())
                || isBlank(req.getPassword())
                || isBlank(req.getFullName())) {
            throw new IllegalArgumentException("Username, password, and full name are required.");
        }
        if (req.getPassword().trim().length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters long.");
        }
        if (req.getRole() == null) {
            throw new IllegalArgumentException("Please select a staff role.");
        }

        String username = req.getUsername().trim().toLowerCase();
        String email = trimToNull(req.getEmail());

        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username '" + username + "' is already taken.");
        }
        if (email != null && userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email '" + email + "' is already registered.");
        }

        Branch assignedBranch;
        if (currentUser.getRole() == Role.MANAGER) {
            // Managers cannot elevate privileges to MANAGER or OWNER
            if (req.getRole() == Role.OWNER || req.getRole() == Role.MANAGER) {
                throw new IllegalArgumentException(
                        "Branch Managers can only create CASHIER or TECHNICIAN accounts.");
            }
            assignedBranch =
                    branchRepository
                            .findById(currentUser.getBranchId())
                            .orElseThrow(() ->
                                    new IllegalStateException(
                                            "Manager's assigned branch not found."));
        } else {
            // OWNER creating staff
            if (req.getRole() == Role.OWNER) {
                assignedBranch = null; // OWNER oversees all branches
            } else {
                if (req.getBranchId() == null) {
                    throw new IllegalArgumentException(
                            "Please select a branch for this staff member.");
                }
                assignedBranch =
                        branchRepository
                                .findById(req.getBranchId())
                                .orElseThrow(() ->
                                        new IllegalArgumentException("Selected branch not found."));
            }
        }

        User user = new User();
        user.setUsername(username);
        // Uses the same BCryptPasswordEncoder bean configured in SecurityConfig
        user.setPasswordHash(passwordEncoder.encode(req.getPassword().trim()));
        user.setFullName(req.getFullName().trim());
        user.setEmail(email);
        user.setRole(req.getRole());
        user.setBranch(assignedBranch);
        user.setActive(true);
        return userRepository.save(user);
    }

    /**
     * Activates or deactivates a staff account (`active = !active`). Immediately blocks/restores
     * login via `CustomUserDetails.isEnabled()`.
     */
    @Transactional
    public User toggleStaffActive(Long targetUserId, CustomUserDetails currentUser) {
        if (targetUserId.equals(currentUser.getId())) {
            throw new IllegalArgumentException("You cannot deactivate your own account.");
        }

        User target =
                userRepository
                        .findById(targetUserId)
                        .orElseThrow(
                                () -> new IllegalArgumentException("Staff account not found."));

        // Managers can only toggle CASHIER/TECHNICIAN inside their own branch
        if (currentUser.getRole() == Role.MANAGER) {
            boolean sameBranch =
                    target.getBranch() != null
                            && target.getBranch().getId().equals(currentUser.getBranchId());
            if (!sameBranch || target.getRole() == Role.OWNER || target.getRole() == Role.MANAGER) {
                throw new SecurityException(
                        "Access denied: Managers can only manage Cashiers and Technicians in their"
                            + " own branch.");
            }
        }

        target.setActive(!target.isActive());
        return userRepository.save(target);
    }

    // =========================================================
    // 6. Owner Global Store Settings (`store_settings` table)
    // =========================================================

    @Transactional(readOnly = true)
    public StoreSettingsFormDto getStoreSettingsForm() {
        StoreSettingsFormDto dto = new StoreSettingsFormDto();
        dto.setTaxRate(
                settingRepository
                        .findById("tax_rate")
                        .map(s -> new BigDecimal(s.getSettingValue().trim()))
                        .orElse(BigDecimal.ZERO));
        dto.setSlowMovingDays(getSlowMovingDaysSetting());
        dto.setReceiptFooterEn(
                settingRepository
                        .findById("receipt_footer_en")
                        .map(StoreSetting::getSettingValue)
                        .orElse("Thank you for shopping at El Winsh!"));
        dto.setReceiptFooterAr(
                settingRepository
                        .findById("receipt_footer_ar")
                        .map(StoreSetting::getSettingValue)
                        .orElse("شكراً لتسوقكم من الونش!"));
        return dto;
    }

    /**
     * Updates global key-value settings. Takes effect immediately on new POS receipts (`tax_rate`,
     * footers) and slow-moving alerts (`slow_moving_days`) without restarting Spring Boot.
     */
    @Transactional
    public void updateStoreSettings(StoreSettingsFormDto form) {
        if (form.getTaxRate() == null
                || form.getTaxRate().compareTo(BigDecimal.ZERO) < 0
                || form.getTaxRate().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("VAT Tax Rate must be between 0 and 100%.");
        }
        if (form.getSlowMovingDays() < 1 || form.getSlowMovingDays() > 365) {
            throw new IllegalArgumentException(
                    "Slow-moving threshold must be between 1 and 365 days.");
        }

        upsertSetting(
                "tax_rate",
                form.getTaxRate().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                "Default VAT percentage applied on POS checkouts");
        upsertSetting(
                "slow_moving_days",
                String.valueOf(form.getSlowMovingDays()),
                "Days without a sale before an in-stock item triggers a slow-moving alert");
        upsertSetting(
                "receipt_footer_en",
                isBlank(form.getReceiptFooterEn())
                        ? "Thank you for shopping at El Winsh!"
                        : form.getReceiptFooterEn().trim(),
                "English footer printed at the bottom of POS receipts");
        upsertSetting(
                "receipt_footer_ar",
                isBlank(form.getReceiptFooterAr())
                        ? "شكراً لتسوقكم من الونش!"
                        : form.getReceiptFooterAr().trim(),
                "Arabic footer printed at the bottom of POS receipts");
    }

    private void upsertSetting(String key, String value, String defaultDescription) {
        StoreSetting setting =
                settingRepository
                        .findById(key)
                        .orElseGet(() -> new StoreSetting(key, value, defaultDescription));
        setting.setSettingValue(value);
        settingRepository.save(setting);
    }

    // =========================================================
    // Internal Date & String Helpers
    // =========================================================

    private LocalDateTime resolvePeriodStart(String period, LocalDateTime now) {
        String p = (period != null) ? period.trim().toLowerCase() : "30d";
        return switch (p) {
            case "today" -> LocalDate.now().atStartOfDay();
            case "7d" -> now.minusDays(7);
            case "all" -> LocalDateTime.of(2020, 1, 1, 0, 0);
            default -> now.minusDays(30); // "30d" default
        };
    }

    private boolean isBlank(String val) {
        return val == null || val.isBlank();
    }

    private String trimToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }
}

package com.elwinsh.store.service;

import com.elwinsh.store.dto.ProductCatalogDto;
import com.elwinsh.store.entity.Branch;
import com.elwinsh.store.entity.BranchInventory;
import com.elwinsh.store.entity.Category;
import com.elwinsh.store.entity.Product;
import com.elwinsh.store.entity.RepairTicket;
import com.elwinsh.store.entity.Warranty;
import com.elwinsh.store.repository.BranchInventoryRepository;
import com.elwinsh.store.repository.BranchRepository;
import com.elwinsh.store.repository.CategoryRepository;
import com.elwinsh.store.repository.ProductRepository;
import com.elwinsh.store.repository.RepairTicketRepository;
import com.elwinsh.store.repository.WarrantyRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Read-only business logic for the public Online Store portal.
 *
 * <p>`@Transactional(readOnly = true)` at the class level tells Hibernate this service only reads
 * data: Hibernate skips creating in-memory "dirty-checking" snapshots of loaded entities, making
 * catalog queries faster and lighter on RAM.
 */
@Service
@Transactional(readOnly = true)
public class StoreService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BranchRepository branchRepository;
    private final BranchInventoryRepository inventoryRepository;
    private final RepairTicketRepository repairTicketRepository;
    private final WarrantyRepository warrantyRepository;

    // Constructor injection (preferred over @Autowired on fields: guarantees immutability and easy
    // testing)
    public StoreService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            BranchRepository branchRepository,
            BranchInventoryRepository inventoryRepository,
            RepairTicketRepository repairTicketRepository,
            WarrantyRepository warrantyRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.branchRepository = branchRepository;
        this.inventoryRepository = inventoryRepository;
        this.repairTicketRepository = repairTicketRepository;
        this.warrantyRepository = warrantyRepository;
    }

    public List<Category> getAllCategories() {
        return categoryRepository.findAllByOrderByIdAsc();
    }

    public List<Branch> getAllBranches() {
        return branchRepository.findAllByOrderByIdAsc();
    }

    /**
     * Loads, filters, and sorts the storefront catalog in just 2 SQL queries total (no N+1
     * queries): Query 1: Filtered active products (+ category) Query 2: All active branch inventory
     * rows (+ branch)
     */
    public List<ProductCatalogDto> getCatalog(
            Long categoryId, String rawQuery, Long branchId, String availability, String sort) {
        // Normalize blank inputs to null / safe defaults before querying
        String query = (rawQuery != null && !rawQuery.isBlank()) ? rawQuery.trim() : null;
        String avail = (availability != null && !availability.isBlank()) ? availability : "all";
        String sortBy = (sort != null && !sort.isBlank()) ? sort : "name_asc";

        // Query 1: Fetch matching active products
        List<Product> products = productRepository.searchActiveProducts(categoryId, query);

        // Query 2 + O(1) lookup map:
        // Groups all 87 inventory rows by productId in one linear pass (HashMap<productId,
        // List<BranchInventory>>).
        // Avoids an O(Products * Inventory) nested loop or firing 29 extra SQL queries.
        Map<Long, List<BranchInventory>> stockByProductId =
                inventoryRepository.findAllActiveWithBranch().stream()
                        .collect(Collectors.groupingBy(bi -> bi.getProduct().getId()));

        // Dynamic Comparator selected via switch expression.
        // Note: Explicit `(ProductCatalogDto dto)` type is required whenever `.reversed()` is
        // chained
        // directly onto `Comparator.comparing(...)` so Java's type inference can resolve the lambda
        // type.
        Comparator<ProductCatalogDto> comparator =
                switch (sortBy) {
                    case "price_asc" -> Comparator.comparing(dto -> dto.getProduct().getPrice());
                    case "price_desc" ->
                            Comparator.comparing(
                                            (ProductCatalogDto dto) -> dto.getProduct().getPrice())
                                    .reversed();
                    case "newest" ->
                            Comparator.comparing(
                                            (ProductCatalogDto dto) -> dto.getProduct().getId())
                                    .reversed();
                    case "stock_desc" ->
                            Comparator.comparingInt((ProductCatalogDto dto) ->
                                            dto.getStockAtBranch(branchId))
                                    .reversed();
                    default ->
                            Comparator.comparing(
                                    dto -> dto.getProduct().getNameEn(),
                                    String.CASE_INSENSITIVE_ORDER);
                };

        // Stream pipeline: wrap into DTO -> filter by branch/availability -> sort -> immutable List
        return products.stream()
                .map(p ->
                        new ProductCatalogDto(
                                p,
                                stockByProductId.getOrDefault(p.getId(), Collections.emptyList())))
                .filter(dto -> matchesAvailability(dto, branchId, avail))
                .sorted(comparator)
                .toList();
    }

    /**
     * Availability rule: - "out_of_stock": strictly items with 0 stock (checked first so users can
     * still view out-of-stock items at a specific branch). - "in_stock" OR a specific branch is
     * picked: only items with quantity > 0 at that branch. - "all" with no branch picked: show
     * everything.
     */
    private boolean matchesAvailability(ProductCatalogDto dto, Long branchId, String availability) {
        int stock = dto.getStockAtBranch(branchId);

        if ("out_of_stock".equals(availability)) {
            return stock == 0;
        }
        if ("in_stock".equals(availability) || branchId != null) {
            return stock > 0;
        }
        return true;
    }

    /**
     * Loads one product's details + 3-branch availability. `.filter(Product::isActive)` prevents
     * visitors from viewing soft-deleted products by guessing their ID in the URL.
     */
    public Optional<ProductCatalogDto> getProductDetail(Long productId) {
        return productRepository
                .findByIdWithCategory(productId)
                .filter(Product::isActive)
                .map(product ->
                        new ProductCatalogDto(
                                product,
                                inventoryRepository.findByProductIdWithBranch(product.getId())));
    }

    public Optional<RepairTicket> findRepairByTrackingCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return Optional.empty();
        }
        // Uppercase normalization lets customers type "rpr-2026-0001" or "RPR-2026-0001" seamlessly
        return repairTicketRepository.findByTrackingCodeWithDetails(rawCode.trim().toUpperCase());
    }

    public Optional<Warranty> findWarrantyBySerial(String rawSerial) {
        if (rawSerial == null || rawSerial.isBlank()) {
            return Optional.empty();
        }
        return warrantyRepository.findBySerialNumberWithDetails(rawSerial.trim());
    }

    public List<Warranty> findWarrantiesByPhone(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            return Collections.emptyList();
        }
        return warrantyRepository.findByCustomerPhoneWithDetails(rawPhone.trim());
    }
}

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

@Service
@Transactional(readOnly = true)
public class StoreService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BranchRepository branchRepository;
    private final BranchInventoryRepository inventoryRepository;
    private final RepairTicketRepository repairTicketRepository;
    private final WarrantyRepository warrantyRepository;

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

    public List<ProductCatalogDto> getCatalog(
            Long categoryId, String rawQuery, Long branchId, String availability, String sort) {
        String query = (rawQuery != null && !rawQuery.isBlank()) ? rawQuery.trim() : null;
        String avail = (availability != null && !availability.isBlank()) ? availability : "all";
        String sortBy = (sort != null && !sort.isBlank()) ? sort : "name_asc";

        List<Product> products = productRepository.searchActiveProducts(categoryId, query);

        Map<Long, List<BranchInventory>> stockByProductId =
                inventoryRepository.findAllActiveWithBranch().stream()
                        .collect(Collectors.groupingBy(bi -> bi.getProduct().getId()));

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

        return products.stream()
                .map(p ->
                        new ProductCatalogDto(
                                p,
                                stockByProductId.getOrDefault(p.getId(), Collections.emptyList())))
                .filter(dto -> matchesAvailability(dto, branchId, avail))
                .sorted(comparator)
                .toList();
    }

    private boolean matchesAvailability(ProductCatalogDto dto, Long branchId, String availability) {
        int stock = dto.getStockAtBranch(branchId);

        if ("out_of_stock".equals(availability)) {
            return stock == 0;
        }
        if ("in_stock".equals(availability) || branchId != null) {
            // Selecting a branch defaults to showing items actually available in that branch
            return stock > 0;
        }
        return true;
    }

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

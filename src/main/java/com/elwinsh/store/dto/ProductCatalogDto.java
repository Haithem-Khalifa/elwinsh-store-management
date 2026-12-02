package com.elwinsh.store.dto;

import com.elwinsh.store.entity.BranchInventory;
import com.elwinsh.store.entity.Product;

import java.util.List;

/**
 * Data Transfer Object (DTO) that bundles a master Product with its 3-branch stock rows and
 * pre-computed availability totals for the Online Store views.
 *
 * <p>WHY A DTO INSTEAD OF ADDING THESE FIELDS TO Product.java: `Product` represents a row in the
 * `products` table; stock lives separately in `branch_inventory`. Keeping view-specific
 * calculations inside a DTO avoids polluting the JPA entity and keeps Thymeleaf templates clean.
 */
public class ProductCatalogDto {

    private final Product product;
    private final List<BranchInventory> branchStocks;
    private final int totalStock;
    private final int availableBranchCount;

    public ProductCatalogDto(Product product, List<BranchInventory> branchStocks) {
        this.product = product;
        this.branchStocks = branchStocks;

        // Java Stream + Method Reference (`BranchInventory::getQuantity` is shorthand for `bi ->
        // bi.getQuantity()`):
        // Sums stock quantities across all branches into one total.
        this.totalStock = branchStocks.stream().mapToInt(BranchInventory::getQuantity).sum();

        // Counts how many of the 3 branches currently have at least 1 unit in stock.
        this.availableBranchCount =
                (int) branchStocks.stream().filter(bi -> bi.getQuantity() > 0).count();
    }

    public Product getProduct() {
        return product;
    }

    public List<BranchInventory> getBranchStocks() {
        return branchStocks;
    }

    public int getTotalStock() {
        return totalStock;
    }

    public int getAvailableBranchCount() {
        return availableBranchCount;
    }

    // JavaBean `is...()` naming lets Thymeleaf read this directly as `${dto.inStock}`
    public boolean isInStock() {
        return totalStock > 0;
    }

    /**
     * Returns stock for one specific branch, or combined stock across all branches if branchId is
     * null. Used by both StoreService (for filtering/sorting) and index.html (for branch stock
     * badges).
     */
    public int getStockAtBranch(Long branchId) {
        if (branchId == null) {
            return totalStock;
        }
        return branchStocks.stream()
                .filter(bi -> bi.getBranch().getId().equals(branchId))
                .mapToInt(BranchInventory::getQuantity)
                .findFirst()
                .orElse(0);
    }

    public boolean isInStockAtBranch(Long branchId) {
        return getStockAtBranch(branchId) > 0;
    }
}

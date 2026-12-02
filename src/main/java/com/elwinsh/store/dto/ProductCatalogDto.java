package com.elwinsh.store.dto;

import com.elwinsh.store.entity.BranchInventory;
import com.elwinsh.store.entity.Product;

import java.util.List;

public class ProductCatalogDto {

    private final Product product;
    private final List<BranchInventory> branchStocks;
    private final int totalStock;
    private final int availableBranchCount;

    public ProductCatalogDto(Product product, List<BranchInventory> branchStocks) {
        this.product = product;
        this.branchStocks = branchStocks;
        this.totalStock = branchStocks.stream().mapToInt(BranchInventory::getQuantity).sum();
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

    public boolean isInStock() {
        return totalStock > 0;
    }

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

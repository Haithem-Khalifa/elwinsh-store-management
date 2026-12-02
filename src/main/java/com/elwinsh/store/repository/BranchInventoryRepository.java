package com.elwinsh.store.repository;

import com.elwinsh.store.entity.BranchInventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Data access layer for per-branch stock (`branch_inventory`). Powers Online Store availability,
 * POS stock deduction, and Dashboard low-stock / slow-moving alerts.
 */
public interface BranchInventoryRepository extends JpaRepository<BranchInventory, Long> {

    // Finds the unique inventory row for one product at one branch (used during POS checkout &
    // restocking)
    Optional<BranchInventory> findByBranchIdAndProductId(Long branchId, Long productId);

    // Chained JOIN FETCH: pulls BranchInventory -> Product -> Category in ONE SQL query for POS &
    // Branch Manager
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.product p JOIN FETCH p.category "
                    + "WHERE bi.branch.id = :branchId AND p.active = true ORDER BY p.nameEn ASC")
    List<BranchInventory> findActiveByBranchId(@Param("branchId") Long branchId);

    // Used by `/store/products/{id}` to display live stock across all 3 branches
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.branch "
                    + "WHERE bi.product.id = :productId ORDER BY bi.branch.id ASC")
    List<BranchInventory> findByProductIdWithBranch(@Param("productId") Long productId);

    /**
     * N+1 QUERY PREVENTION (added in Phase 5): Instead of querying `findByProductIdWithBranch` 29
     * separate times in a loop for the catalog page, this single query loads all active inventory
     * rows across all 3 branches at once, and `StoreService` groups them by `productId` into a
     * HashMap in O(n) memory.
     */
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.branch JOIN FETCH bi.product p "
                    + "WHERE p.active = true ORDER BY bi.branch.id ASC")
    List<BranchInventory> findAllActiveWithBranch();

    // Low-stock alerts (quantity <= reorderLevel): scoped to one branch (Manager) or all branches
    // (Owner)
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.product JOIN FETCH bi.branch WHERE"
                    + " bi.branch.id = :branchId AND bi.quantity <= bi.reorderLevel ORDER BY"
                    + " bi.quantity ASC")
    List<BranchInventory> findLowStockByBranch(@Param("branchId") Long branchId);

    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.product JOIN FETCH bi.branch "
                    + "WHERE bi.quantity <= bi.reorderLevel ORDER BY bi.branch.id, bi.quantity ASC")
    List<BranchInventory> findAllLowStock();

    // Slow-moving stock alerts: items still on shelves (`quantity > 0`) that have never sold
    // (`lastSoldAt IS NULL`)
    // or haven't sold since `cutoffDate` (calculated from `store_settings.slow_moving_days`)
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.product JOIN FETCH bi.branch "
                    + "WHERE bi.branch.id = :branchId AND bi.quantity > 0 "
                    + "AND (bi.lastSoldAt IS NULL OR bi.lastSoldAt < :cutoffDate)")
    List<BranchInventory> findSlowMovingByBranch(
            @Param("branchId") Long branchId, @Param("cutoffDate") LocalDateTime cutoffDate);

    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.product JOIN FETCH bi.branch WHERE"
                    + " bi.quantity > 0 AND (bi.lastSoldAt IS NULL OR bi.lastSoldAt < :cutoffDate)")
    List<BranchInventory> findAllSlowMoving(@Param("cutoffDate") LocalDateTime cutoffDate);

    // Management inventory table: loads stock rows with branch, product, and category in ONE query.
    // Supports optional `:branchId` (null = Owner viewing all 3 branches; non-null = single
    // branch).
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.branch JOIN FETCH bi.product p JOIN"
                + " FETCH p.category WHERE p.active = true AND (:branchId IS NULL OR bi.branch.id ="
                + " :branchId) ORDER BY bi.branch.id ASC, p.nameEn ASC")
    List<BranchInventory> findInventoryForManagement(@Param("branchId") Long branchId);

    // Loads one inventory row + its branch & product for authorized restock / reorder-level updates
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.branch JOIN FETCH bi.product WHERE"
                + " bi.id = :id")
    Optional<BranchInventory> findByIdWithBranchAndProduct(@Param("id") Long id);
}

package com.elwinsh.store.repository;

import com.elwinsh.store.entity.BranchInventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BranchInventoryRepository extends JpaRepository<BranchInventory, Long> {

    Optional<BranchInventory> findByBranchIdAndProductId(Long branchId, Long productId);

    // Used by POS & Branch Manager to list products stocked in a specific branch
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.product p JOIN FETCH p.category "
                    + "WHERE bi.branch.id = :branchId AND p.active = true ORDER BY p.nameEn ASC")
    List<BranchInventory> findActiveByBranchId(@Param("branchId") Long branchId);

    // Used by Online Store product details to show availability across all 3 branches
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.branch "
                    + "WHERE bi.product.id = :productId ORDER BY bi.branch.id ASC")
    List<BranchInventory> findByProductIdWithBranch(@Param("productId") Long productId);

    // Low-stock alerts (single branch & all branches)
    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.product JOIN FETCH bi.branch WHERE"
                    + " bi.branch.id = :branchId AND bi.quantity <= bi.reorderLevel ORDER BY"
                    + " bi.quantity ASC")
    List<BranchInventory> findLowStockByBranch(@Param("branchId") Long branchId);

    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.product JOIN FETCH bi.branch "
                    + "WHERE bi.quantity <= bi.reorderLevel ORDER BY bi.branch.id, bi.quantity ASC")
    List<BranchInventory> findAllLowStock();

    // Slow-moving items (in stock, but not sold since cutoffDate)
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

    @Query(
            "SELECT bi FROM BranchInventory bi JOIN FETCH bi.branch JOIN FETCH bi.product p "
                    + "WHERE p.active = true ORDER BY bi.branch.id ASC")
    List<BranchInventory> findAllActiveWithBranch();
}

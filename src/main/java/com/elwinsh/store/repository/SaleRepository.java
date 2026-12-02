package com.elwinsh.store.repository;

import com.elwinsh.store.entity.Sale;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Data access layer for POS sales receipts (`sales`). */
public interface SaleRepository extends JpaRepository<Sale, Long> {

    /**
     * Loads a complete printable receipt in ONE query: - `JOIN FETCH` for mandatory links
     * (`branch`, `cashier`) - `LEFT JOIN FETCH` for optional `customer` (walk-in buyers have NULL
     * customer_id) - `LEFT JOIN FETCH s.items i LEFT JOIN FETCH i.product` pulls every line item
     * and its Product name
     */
    @Query(
            "SELECT s FROM Sale s JOIN FETCH s.branch JOIN FETCH s.cashier LEFT JOIN FETCH"
                    + " s.customer LEFT JOIN FETCH s.items i LEFT JOIN FETCH i.product WHERE"
                    + " s.invoiceNumber = :invoiceNumber")
    Optional<Sale> findByInvoiceNumberWithDetails(@Param("invoiceNumber") String invoiceNumber);

    // Recent sales list for one branch, newest first
    List<Sale> findByBranchIdOrderBySaleDateDesc(Long branchId);

    // Date-range queries (e.g., today's sales or monthly revenue) for Branch Manager vs. Owner
    // analytics
    List<Sale> findByBranchIdAndSaleDateBetweenOrderBySaleDateDesc(
            Long branchId, LocalDateTime start, LocalDateTime end);

    List<Sale> findBySaleDateBetweenOrderBySaleDateDesc(LocalDateTime start, LocalDateTime end);

    // Loads recent sales for a branch WITH cashier and optional customer in ONE SQL query
    // (`LEFT JOIN FETCH s.customer` ensures walk-in sales with customer_id = NULL are not hidden)
    @Query(
            "SELECT s FROM Sale s JOIN FETCH s.cashier LEFT JOIN FETCH s.customer "
                    + "WHERE s.branch.id = :branchId ORDER BY s.saleDate DESC")
    List<Sale> findByBranchIdWithDetails(@Param("branchId") Long branchId);

    /**
     * Loads sales WITH branch, cashier, line items, and products in ONE query for Dashboard KPIs &
     * profit math.
     *
     * <p>WHY `DISTINCT` IS USED WITH `LEFT JOIN FETCH s.items`: Joining a 1-to-Many collection
     * (`Sale` -> `SaleItem`) repeats the parent `Sale` row in the SQL result set once per line
     * item. `SELECT DISTINCT` tells Hibernate to deduplicate parent `Sale` objects in memory so a
     * 3-item invoice is counted ONCE instead of 3 times in revenue/order totals.
     *
     * <p>Optional `:branchId` trick: when OWNER views "All Branches" (`branchId == null`), all 3
     * branches are included.
     */
    @Query(
            "SELECT DISTINCT s FROM Sale s JOIN FETCH s.branch JOIN FETCH s.cashier "
                    + "LEFT JOIN FETCH s.items i LEFT JOIN FETCH i.product "
                    + "WHERE (:branchId IS NULL OR s.branch.id = :branchId) "
                    + "AND s.saleDate >= :start AND s.saleDate <= :end "
                    + "ORDER BY s.saleDate DESC")
    List<Sale> findSalesWithItemsForAnalytics(
            @Param("branchId") Long branchId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}

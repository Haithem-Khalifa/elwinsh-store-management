package com.elwinsh.store.repository;

import com.elwinsh.store.entity.Sale;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    @Query(
            "SELECT s FROM Sale s JOIN FETCH s.branch JOIN FETCH s.cashier LEFT JOIN FETCH"
                + " s.customer LEFT JOIN FETCH s.items i LEFT JOIN FETCH i.product WHERE"
                + " s.invoiceNumber = :invoiceNumber")
    Optional<Sale> findByInvoiceNumberWithDetails(@Param("invoiceNumber") String invoiceNumber);

    List<Sale> findByBranchIdOrderBySaleDateDesc(Long branchId);

    List<Sale> findByBranchIdAndSaleDateBetweenOrderBySaleDateDesc(
            Long branchId, LocalDateTime start, LocalDateTime end);

    List<Sale> findBySaleDateBetweenOrderBySaleDateDesc(LocalDateTime start, LocalDateTime end);
}

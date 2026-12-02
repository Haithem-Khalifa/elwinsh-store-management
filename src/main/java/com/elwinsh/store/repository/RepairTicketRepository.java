package com.elwinsh.store.repository;

import com.elwinsh.store.entity.RepairTicket;
import com.elwinsh.store.entity.enums.RepairStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Data access layer for repair desk tickets (`repair_tickets`).
 *
 * <p>`LEFT JOIN FETCH` is used on `technician` and `warranty` because newly created tickets have no
 * assigned technician yet (`technician_id = NULL`) and out-of-warranty repairs have `warranty_id =
 * NULL`.
 */
public interface RepairTicketRepository extends JpaRepository<RepairTicket, Long> {

    // Public tracker (`/store/track-repair`) & internal ticket detail lookup
    @Query(
            "SELECT r FROM RepairTicket r JOIN FETCH r.branch JOIN FETCH r.customer "
                    + "LEFT JOIN FETCH r.technician LEFT JOIN FETCH r.warranty "
                    + "WHERE r.trackingCode = :trackingCode")
    Optional<RepairTicket> findByTrackingCodeWithDetails(
            @Param("trackingCode") String trackingCode);

    // Filters one branch's repair queue by a list of statuses (e.g., all active repairs excluding
    // COMPLETED/CANCELLED)
    @Query(
            "SELECT r FROM RepairTicket r JOIN FETCH r.customer LEFT JOIN FETCH r.technician LEFT"
                + " JOIN FETCH r.warranty WHERE r.branch.id = :branchId AND r.status IN :statuses"
                + " ORDER BY r.createdAt DESC")
    List<RepairTicket> findByBranchIdAndStatusIn(
            @Param("branchId") Long branchId, @Param("statuses") List<RepairStatus> statuses);

    // Full repair history for a branch, newest first
    @Query(
            "SELECT r FROM RepairTicket r JOIN FETCH r.branch JOIN FETCH r.customer LEFT JOIN FETCH"
                + " r.technician WHERE r.branch.id = :branchId ORDER BY r.createdAt DESC")
    List<RepairTicket> findByBranchIdWithDetails(@Param("branchId") Long branchId);
}

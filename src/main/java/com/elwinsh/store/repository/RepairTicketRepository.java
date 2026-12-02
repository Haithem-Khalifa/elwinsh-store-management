package com.elwinsh.store.repository;

import com.elwinsh.store.entity.RepairTicket;
import com.elwinsh.store.entity.enums.RepairStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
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

    // Used by the public tracker (`/store/track-repair`) to load full ticket context in 1 query
    @Query(
            "SELECT r FROM RepairTicket r JOIN FETCH r.branch JOIN FETCH r.customer "
                    + "LEFT JOIN FETCH r.technician LEFT JOIN FETCH r.warranty "
                    + "WHERE r.trackingCode = :trackingCode")
    Optional<RepairTicket> findByTrackingCodeWithDetails(
            @Param("trackingCode") String trackingCode);

    /**
     * Used by the internal Repair Desk detail page (`/pos/repairs/{id}`). Chains `LEFT JOIN FETCH
     * r.warranty w LEFT JOIN FETCH w.product` so Thymeleaf can display the covered product's name
     * and expiration date without hitting LazyInitializationException.
     */
    @Query(
            "SELECT r FROM RepairTicket r JOIN FETCH r.branch JOIN FETCH r.customer LEFT JOIN FETCH"
                + " r.technician LEFT JOIN FETCH r.warranty w LEFT JOIN FETCH w.product WHERE r.id"
                + " = :id")
    Optional<RepairTicket> findByIdWithDetails(@Param("id") Long id);

    // Filters one branch's repair queue by a list of statuses (e.g., active repairs or ready for
    // pickup)
    @Query(
            "SELECT r FROM RepairTicket r JOIN FETCH r.customer LEFT JOIN FETCH r.technician LEFT"
                + " JOIN FETCH r.warranty WHERE r.branch.id = :branchId AND r.status IN :statuses"
                + " ORDER BY r.createdAt DESC")
    List<RepairTicket> findByBranchIdAndStatusIn(
            @Param("branchId") Long branchId, @Param("statuses") List<RepairStatus> statuses);

    // Full repair history for a branch, newest first (includes optional warranty for queue badges)
    @Query(
            "SELECT r FROM RepairTicket r JOIN FETCH r.branch JOIN FETCH r.customer "
                    + "LEFT JOIN FETCH r.technician LEFT JOIN FETCH r.warranty "
                    + "WHERE r.branch.id = :branchId ORDER BY r.createdAt DESC")
    List<RepairTicket> findByBranchIdWithDetails(@Param("branchId") Long branchId);

    // Guard check when generating a new unique tracking code
    boolean existsByTrackingCode(String trackingCode);

    // Loads completed repairs in a date window for Dashboard repair revenue KPIs (branchId = null
    // -> all branches)
    @Query(
            "SELECT r FROM RepairTicket r JOIN FETCH r.branch "
                    + "WHERE r.status = :status "
                    + "AND (:branchId IS NULL OR r.branch.id = :branchId) "
                    + "AND r.completedAt >= :start AND r.completedAt <= :end")
    List<RepairTicket> findCompletedForAnalytics(
            @Param("status") RepairStatus status,
            @Param("branchId") Long branchId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    // Lightweight SQL COUNT for the "Active Repairs" KPI card (avoids loading full ticket rows just
    // to count them)
    @Query(
            "SELECT COUNT(r) FROM RepairTicket r "
                    + "WHERE r.status IN :statuses "
                    + "AND (:branchId IS NULL OR r.branch.id = :branchId)")
    long countByStatusInAndOptionalBranch(
            @Param("statuses") List<RepairStatus> statuses, @Param("branchId") Long branchId);
}

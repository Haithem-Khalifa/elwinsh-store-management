package com.elwinsh.store.repository;

import com.elwinsh.store.entity.Warranty;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Data access layer for device warranties (`warranties`). Used by both the public Warranty Checker
 * (`/store/warranty`) and the internal Repair Desk (`/pos/repairs`).
 */
public interface WarrantyRepository extends JpaRepository<Warranty, Long> {

    // Loads warranty + product + customer in 1 query for serial/IMEI verification
    @Query(
            "SELECT w FROM Warranty w JOIN FETCH w.product JOIN FETCH w.customer "
                    + "WHERE w.serialNumber = :serialNumber")
    Optional<Warranty> findBySerialNumberWithDetails(@Param("serialNumber") String serialNumber);

    // Lists all warranties registered under a customer's phone number, newest expiration first
    @Query(
            "SELECT w FROM Warranty w JOIN FETCH w.product JOIN FETCH w.customer "
                    + "WHERE w.customer.phone = :phone ORDER BY w.endDate DESC")
    List<Warranty> findByCustomerPhoneWithDetails(@Param("phone") String phone);

    // Prevents registering the same device serial/IMEI twice at POS checkout
    boolean existsBySerialNumber(String serialNumber);

    // Loads all warranties created during a specific Sale so the printable receipt can list
    // each device's registered serial number and warranty end date
    @Query("SELECT w FROM Warranty w JOIN FETCH w.product WHERE w.saleItem.sale.id = :saleId")
    List<Warranty> findBySaleIdWithProduct(@Param("saleId") Long saleId);
}

package com.elwinsh.store.repository;

import com.elwinsh.store.entity.Warranty;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WarrantyRepository extends JpaRepository<Warranty, Long> {

    @Query(
            "SELECT w FROM Warranty w JOIN FETCH w.product JOIN FETCH w.customer "
                    + "WHERE w.serialNumber = :serialNumber")
    Optional<Warranty> findBySerialNumberWithDetails(@Param("serialNumber") String serialNumber);

    @Query(
            "SELECT w FROM Warranty w JOIN FETCH w.product JOIN FETCH w.customer "
                    + "WHERE w.customer.phone = :phone ORDER BY w.endDate DESC")
    List<Warranty> findByCustomerPhoneWithDetails(@Param("phone") String phone);

    boolean existsBySerialNumber(String serialNumber);
}

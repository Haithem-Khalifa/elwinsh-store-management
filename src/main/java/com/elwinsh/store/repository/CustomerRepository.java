package com.elwinsh.store.repository;

import com.elwinsh.store.entity.Customer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Data access layer for store customers (`customers`). */
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    // Exact phone lookup: prevents duplicate customer rows when a returning buyer checks out or
    // drops off a repair
    Optional<Customer> findByPhone(String phone);

    // Derived partial-match search (equivalent to `WHERE LOWER(full_name) LIKE %name% OR phone LIKE
    // %phone%`)
    // Used in POS customer lookup autocomplete
    List<Customer> findByFullNameContainingIgnoreCaseOrPhoneContaining(String name, String phone);
}

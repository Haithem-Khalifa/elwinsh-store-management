package com.elwinsh.store.repository;

import com.elwinsh.store.entity.StoreSetting;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access layer for Owner-editable global settings (`store_settings`).
 *
 * <p>Notice the ID type is `String` instead of `Long` because `StoreSetting`'s primary key is the
 * natural text key `setting_key` (e.g., `findById("tax_rate")`). Built-in JpaRepository methods
 * cover all our needs here, so no custom methods are required.
 */
public interface StoreSettingRepository extends JpaRepository<StoreSetting, String> {}

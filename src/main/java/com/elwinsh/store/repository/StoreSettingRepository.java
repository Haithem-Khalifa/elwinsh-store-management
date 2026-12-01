package com.elwinsh.store.repository;

import com.elwinsh.store.entity.StoreSetting;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreSettingRepository extends JpaRepository<StoreSetting, String> {}

package com.example.partsearch.postgres;

import com.example.partsearch.postgres.entity.InventoryEntity;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryRepository extends JpaRepository<InventoryEntity, Long> {

}

package com.example.partsearch.service;

import com.example.partsearch.postgres.entity.InventoryEntity;
import com.example.partsearch.postgres.entity.SkuEntity;
import com.example.partsearch.postgres.repository.InventoryRepository;
import com.example.partsearch.postgres.repository.SkuRepository;
import com.example.partsearch.service.dto.WarehouseStock;
import com.example.partsearch.service.exception.SkuNotFoundException;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Live stock. It is never indexed: the index could be out of date the moment it is written. */
@Service
@RequiredArgsConstructor
public class InventoryService {

	private final InventoryRepository inventory;

	private final SkuRepository skus;

	/** Stock here (in the store) for each id. A part without an inventory row has none. */
	public Map<Long, Integer> onHand(Collection<Long> skuIds) {
		Map<Long, Integer> onHand = new HashMap<>();
		for (InventoryEntity row : inventory.findAllById(skuIds)) {
			onHand.put(row.getSkuId(), row.getOnHand());
		}
		return onHand;
	}

	/** The warehouse count for the "check warehouse inventory" button. */
	public WarehouseStock warehouseCheck(String skuCode) {
		SkuEntity sku = skus.findBySkuCode(skuCode).orElseThrow(() -> new SkuNotFoundException(skuCode));
		int warehouse = inventory.findById(sku.getId()).map(InventoryEntity::getWarehouse).orElse(0);
		return new WarehouseStock(sku.getSkuCode(), sku.getName(), warehouse);
	}

}

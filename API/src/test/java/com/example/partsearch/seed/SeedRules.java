package com.example.partsearch.seed;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Checks the rules of docs/data-rules.md that span rows, against the CSV files of a data set.
 * The rule ids are in the messages. Range checks (F8, I2 to I4) are not checked yet.
 */
final class SeedRules {

	private SeedRules() {
	}

	static List<String> violations(Path dir) throws IOException {
		List<String> problems = new ArrayList<>();
		List<Map<String, String>> brands = read(dir, "brand.csv");
		List<Map<String, String>> brandMakes = read(dir, "brand_make.csv");
		List<Map<String, String>> vehicles = read(dir, "vehicle.csv");
		List<Map<String, String>> categories = read(dir, "category.csv");
		List<Map<String, String>> skus = read(dir, "sku.csv");
		List<Map<String, String>> fitment = read(dir, "fitment.csv");
		List<Map<String, String>> inventory = read(dir, "inventory.csv");

		Map<String, Map<String, String>> brandById = index(brands, "id");
		Map<String, Map<String, String>> vehicleById = index(vehicles, "id");
		Map<String, Map<String, String>> categoryById = index(categories, "id");

		// B1, B2: one OEM brand for each make, and a brand covers the makes in brand_make.
		Map<String, Set<String>> makesByBrand = new LinkedHashMap<>();
		for (Map<String, String> r : brandMakes) {
			makesByBrand.computeIfAbsent(r.get("brand_id"), k -> new HashSet<>()).add(r.get("make"));
		}
		Set<String> vehicleMakes = new HashSet<>();
		vehicles.forEach(v -> vehicleMakes.add(v.get("make")));
		Map<String, Integer> oemBrandsByMake = new TreeMap<>();
		for (Map<String, String> b : brands) {
			if (!Set.of("OEM", "AFTERMARKET").contains(b.get("type"))) {
				problems.add("B1: brand " + b.get("name") + " has type " + b.get("type"));
			}
			if (b.get("type").equals("OEM")) {
				for (String make : makesByBrand.getOrDefault(b.get("id"), Set.of())) {
					oemBrandsByMake.merge(make, 1, Integer::sum);
				}
			}
			else if (makesByBrand.containsKey(b.get("id"))) {
				problems.add("B4: aftermarket brand " + b.get("name") + " covers makes");
			}
		}
		for (String make : vehicleMakes) {
			if (!Integer.valueOf(1).equals(oemBrandsByMake.get(make))) {
				problems.add("B2: make " + make + " has " + oemBrandsByMake.getOrDefault(make, 0) + " OEM brands");
			}
		}

		// Fitment by SKU
		Map<String, Set<String>> vehiclesBySku = new LinkedHashMap<>();
		for (Map<String, String> f : fitment) {
			if (!vehicleById.containsKey(f.get("vehicle_id"))) {
				problems.add("F7: fitment names unknown vehicle " + f.get("vehicle_id"));
			}
			vehiclesBySku.computeIfAbsent(f.get("sku_id"), k -> new HashSet<>()).add(f.get("vehicle_id"));
		}

		// SKU rules
		Set<String> codes = new HashSet<>();
		Map<String, List<Map<String, String>>> groups = new LinkedHashMap<>();
		for (Map<String, String> s : skus) {
			String id = s.get("id");
			Map<String, String> brand = brandById.get(s.get("brand_id"));
			Map<String, String> category = categoryById.get(s.get("category_id"));
			if (!codes.add(s.get("sku_code"))) {
				problems.add("S1: duplicate SKU code " + s.get("sku_code"));
			}
			if (category == null || !category.get("is_leaf").equals("true")) {
				problems.add("S1: SKU " + id + " is not in a leaf category");
			}
			if (brand == null) {
				problems.add("S1: SKU " + id + " has an unknown brand");
				continue;
			}
			boolean universal = s.get("universal").equals("true");
			Set<String> fits = vehiclesBySku.getOrDefault(id, Set.of());
			if (universal && !fits.isEmpty()) {
				problems.add("S4: universal SKU " + id + " has fitment");
			}
			if (!universal && fits.isEmpty()) {
				problems.add("F1: SKU " + id + " has no fitment");
			}
			if (brand.get("type").equals("OEM")) {
				Set<String> covered = makesByBrand.getOrDefault(brand.get("id"), Set.of());
				for (String vehicleId : fits) {
					String make = vehicleById.get(vehicleId).get("make");
					if (!covered.contains(make)) {
						problems.add("B5: OEM SKU " + id + " (" + brand.get("name") + ") fits a " + make);
						break;
					}
				}
			}
			groups.computeIfAbsent(s.get("interchange_group_id"), k -> new ArrayList<>()).add(s);
		}

		// Interchange group rules
		for (Map.Entry<String, List<Map<String, String>>> e : groups.entrySet()) {
			List<Map<String, String>> members = e.getValue();
			String group = e.getKey();
			boolean universal = members.get(0).get("universal").equals("true");
			if (universal) {
				if (members.size() != 1) {
					problems.add("IG6: universal group " + group + " has " + members.size() + " SKUs");
				}
				continue;
			}
			List<Map<String, String>> oem = members.stream()
					.filter(m -> brandById.get(m.get("brand_id")).get("type").equals("OEM")).toList();
			Set<String> aftermarketBrands = new HashSet<>();
			int aftermarket = 0;
			Set<String> categoriesInGroup = new HashSet<>();
			double oemPrice = oem.isEmpty() ? 0 : Double.parseDouble(oem.get(0).get("price"));
			Set<String> oemVehicles = oem.isEmpty() ? Set.of() : vehiclesBySku.getOrDefault(oem.get(0).get("id"), Set.of());
			for (Map<String, String> m : members) {
				categoriesInGroup.add(m.get("category_id"));
				if (m.get("universal").equals("true")) {
					problems.add("IG2: group " + group + " mixes universal and fitted SKUs");
				}
				if (!brandById.get(m.get("brand_id")).get("type").equals("OEM")) {
					aftermarket++;
					if (!aftermarketBrands.add(m.get("brand_id"))) {
						problems.add("IG5: group " + group + " repeats a brand");
					}
					if (Double.parseDouble(m.get("price")) >= oemPrice) {
						problems.add("S3: aftermarket SKU " + m.get("id") + " costs at least as much as the OEM SKU");
					}
					Set<String> mine = vehiclesBySku.getOrDefault(m.get("id"), Set.of());
					long shared = oemVehicles.stream().filter(mine::contains).count();
					if (!oemVehicles.isEmpty() && shared < 0.8 * oemVehicles.size()) {
						problems.add("IG4: aftermarket SKU " + m.get("id") + " fits under 80% of the OEM vehicles");
					}
				}
			}
			if (oem.size() != 1 || aftermarket < 2) {
				problems.add("IG2: group " + group + " has " + oem.size() + " OEM and " + aftermarket
						+ " aftermarket SKUs");
			}
			if (categoriesInGroup.size() != 1) {
				problems.add("IG3: group " + group + " spans " + categoriesInGroup.size() + " categories");
			}
		}

		// I1: one inventory row for each SKU, never negative.
		Set<String> stocked = new HashSet<>();
		for (Map<String, String> i : inventory) {
			if (!stocked.add(i.get("sku_id"))) {
				problems.add("I1: SKU " + i.get("sku_id") + " has two inventory rows");
			}
			if (Integer.parseInt(i.get("on_hand")) < 0 || Integer.parseInt(i.get("warehouse")) < 0) {
				problems.add("I1: SKU " + i.get("sku_id") + " has negative stock");
			}
		}
		for (Map<String, String> s : skus) {
			if (!stocked.contains(s.get("id"))) {
				problems.add("I1: SKU " + s.get("id") + " has no inventory row");
			}
		}
		return problems;
	}

	private static Map<String, Map<String, String>> index(List<Map<String, String>> rows, String key) {
		Map<String, Map<String, String>> map = new LinkedHashMap<>();
		rows.forEach(r -> map.put(r.get(key), r));
		return map;
	}

	private static List<Map<String, String>> read(Path dir, String file) throws IOException {
		return Csv.read(Csv.readText(dir, file));
	}

}

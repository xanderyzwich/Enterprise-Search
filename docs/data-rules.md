# Data rules

Rules that the synthetic catalog must satisfy. The test `SeedRules` checks these rules on generated data and on the committed data: B1, B2, B4, B5, S1, S3, S4, F1, F7, IG1 to IG6 and I1. The generator keeps the others by construction. Not tested yet: the range checks (F8, I2 to I4), S2, S5 and S6. They do not depend on how the data is made.
A validation test checks every rule against the loaded data, so a rule change means a test
change. Each rule has an id for the test names and the commit messages.

All data is synthetic. Vehicle makes and models are public names. Brands, part numbers and
fitment are invented. See [seed README](../API/src/main/resources/seed/README.md) for the
input files.

## Brands

| Id | Rule |
|---|---|
| B1 | Every brand has a type: `OEM` or `AFTERMARKET`. |
| B2 | Each vehicle make has exactly one OEM brand. The name is `<Make> OEM`, for example `Toyota OEM`. The data set has 8 OEM brands. |
| B3 | A brand covers one or more makes (the `brand_make` table). Each OEM brand covers one make now. The table lets one OEM brand cover sister makes later. |
| B4 | Aftermarket brands are invented names. They cover no particular make and can fit any make. |
| B5 | An OEM SKU fits only vehicles whose make its brand covers. |

## SKUs

| Id | Rule |
|---|---|
| S1 | Every SKU has one leaf category, one brand and one unique SKU code. The SKU code is the part number shown to the user. |
| S2 | The price is a positive amount with two decimals. It falls inside the price range of the category. |
| S3 | Within an interchange group, every aftermarket SKU costs less than the OEM SKU. The ratio is set in the specs (the aftermarket price is about 55% to 85% of the OEM price). |
| S4 | A SKU is `universal` (fits any vehicle) or has fitment. It is never both. |
| S5 | Universal parts are only in categories marked universal in the specs, such as floor mats, tire gauges and motor oil. |
| S6 | Attribute names and values come from the attribute list of the category. No SKU has an attribute that its category does not define. |

## Interchange groups

An interchange group is the set of SKUs that can replace each other: one OEM SKU and its
aftermarket alternatives. Each SKU stores the group in `interchange_group_id`. The data is
made one group at a time: pick a category and an application, create the OEM SKU, then
create the aftermarket alternatives.

| Id | Rule |
|---|---|
| IG1 | Every SKU belongs to exactly one interchange group. |
| IG2 | A group of fitted (not universal) SKUs has exactly one OEM SKU and at least two aftermarket SKUs from different brands. |
| IG3 | All SKUs in a group have the same leaf category. |
| IG4 | The group belongs to one make, the make of its OEM brand (B5). An aftermarket SKU fits at least 80% of the vehicles of the OEM SKU. In the first version it fits exactly the same vehicles. Later it can fit more, for example later years or other makes. |
| IG5 | A brand appears at most once in a group. |
| IG6 | A universal SKU is a group of one. It needs no OEM SKU. |
| IG7 | The alternatives of a SKU are the other SKUs in its group. An aftermarket SKU replaces the OEM SKU of its group. |

## Fitment

A **fitment scope** is a make, a model, a year range and an optional list of engines. Each
SKU has one or more scopes. The loader expands the scopes into `fitment(sku_id, vehicle_id)`
rows.

| Id | Rule |
|---|---|
| F1 | A SKU that is not universal has at least one fitment row. |
| F2 | A scope covers whole generations. A part never fits half of a generation (see F6). |
| F3 | Scope shape 1, **one generation**: the part changed with the redesign. |
| F4 | Scope shape 2, **one model across generations**: the part did not change. For example, one part fits the Camry from 2012 to 2024. |
| F5 | Scope shape 3, **a group of models** (not in the first version): the part fits several models in the same or similar years. The groups would come from a file, `fitment_groups.csv`. Aftermarket SKUs could use groups that cross makes. OEM SKUs would use only the members that belong to their own make (B5). |
| F6 | An engine list applies only to categories marked engine-specific in the specs (for example spark plugs, ignition coils, oxygen sensors, fuel pumps). Other parts fit every engine of the covered generations. |
| F7 | A scope never names a vehicle that does not exist. A year range is clipped to the years of the generations that exist. |
| F8 | The test checks the mix as ranges, not exact values. At least 30% of non-universal SKUs fit more than one model. At least 40% span more than one generation. The average fitted SKU fits 5 to 40 vehicles (the first version averages about 10). |

## Inventory

The system has one store. "On hand" means the stock in that store. "Warehouse" means the
stock in the distribution warehouse.

| Id | Rule |
|---|---|
| I1 | Every SKU has exactly one inventory row. Both counts are zero or more. |
| I2 | The mix is checked as ranges. About 5% to 10% of SKUs have no stock anywhere. Some SKUs have no stock in the store but stock in the warehouse. Most SKUs have stock in the store. |
| I3 | Universal parts and consumables (filters, oil, wipers) have more stock than rare parts. |
| I4 | The warehouse count is at least the store count for most SKUs. |

## Generation

| Id | Rule |
|---|---|
| G1 | The same seed and the same input files give the same output, byte for byte. |
| G2 | The data uses no random UUIDs, no current time and no hash iteration order. |
| G3 | A few golden SKUs are planted by hand. The relevance tests use them as known results. They follow every rule above. |

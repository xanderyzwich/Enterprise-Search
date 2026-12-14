# Seed data

Fixed input files for the data generator. All data is synthetic. The vehicle makes and
models are public names. The generation years and engines are approximate and are not a
source of truth. The manufacturers, part numbers and fitment are invented.

## Files

| File | Contents |
|---|---|
| `vehicle_generations.csv` | One row for each vehicle generation: make, model, generation code, first and last model year, and the engines (separated by `;`). |
| `categories.csv` | The category tree: `path` (for example `brakes/brake-pads`) and `name`. A path with no `/` is a top-level group. |

Fitment follows generations, because a part fits all model years of a generation. The
generator expands each generation into one vehicle for each year and engine. The current
file gives 8 makes, 32 models and 95 generations, which expand to 814 vehicles. The tree
has 12 groups and 81 leaf categories.

The rules for brands, SKUs, fitment and inventory are in
[docs/data-rules.md](../../../../../docs/data-rules.md).

## How parts are generated

A command-line program in this project builds the catalog one interchange group at a time
(see [docs/data-rules.md](../../../../../docs/data-rules.md)). It uses only the JDK, so it
runs without Spring or a database. The code is
[SeedGenerator.java](../../java/com/example/partsearch/seed/SeedGenerator.java).

```bash
API/scripts/seed.sh                          # 50,000 SKUs, seed 42, into DataSources/Postgres/seed
API/scripts/seed.sh --count 500 --seed 7     # a small or different data set
```

Input files in this directory:

| File | Contents |
|---|---|
| `vehicle_generations.csv`, `categories.csv` | The fixed vehicles and categories |
| `part_specs.csv` | One row for each leaf category: archetype, part name, price range, universal or not, engine-specific or not, and how much stock it usually has |
| `part_archetypes.csv` | Nine archetypes. Each one lists two attributes and their allowed values. |
| `brands.csv` | The invented aftermarket brands |

Steps for each group:

1. Pick a leaf category. A universal category gives one SKU. Any other gives a fitted group.
2. Pick an application: a make, a model and a generation. Sometimes (30%) the next
   generation of the same model is included, because the part did not change. For an
   engine-specific part, pick some of the engines.
3. Create the OEM SKU of that make. Then create two to five aftermarket SKUs from different
   brands. Each price is a share of the OEM price (55% to 85%). All SKUs share the group id and the fitment.
4. Give every SKU a stock level, from the stock rating of its category.

The random generator is seeded (`java.util.SplittableRandom`). The same seed, count and
input files give the same files, byte for byte. The generator uses no random UUIDs, no
current time and no hash iteration order. The last groups are sized to reach the exact
count.

The output is gzipped CSV, one file for each table. The files are committed to the
repository, and `DataSources/Postgres/load.sh` loads them. `CommittedSeedDataTests` checks
that the committed files are what the generator makes and that they follow the rules.

Not in the first version: `fitment_groups.csv` (parts that fit several models), aftermarket
SKUs that fit more than the OEM part, and hand-planted golden SKUs for the relevance tests.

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

## How parts are generated (planned)

A command-line runner in this project, not a hand-written dataset. It builds the catalog one
interchange group at a time (see [docs/data-rules.md](../../../../../docs/data-rules.md)):

1. **Part specs.** A spec file for each leaf category describes its parts:
   - name patterns, the brand pool and a price range
   - the attributes (name, type, allowed values)
   - the fitment scope (universal, by generation or by engine)
   - the stock level (how much stock a part usually has)
2. **Groups.** For each group the generator picks a leaf category and an application: a
   make, a model, a year range and optional engines. It creates the OEM SKU of that make,
   then 2 to 6 aftermarket alternatives with different brands and price tiers. An
   alternative can fit a little more than the OEM part (for example later years, or other
   makes through `fitment_groups.csv`). All SKUs of a group get the same
   `interchange_group_id`. About 6,000 groups give about 50,000 SKUs. The last groups are
   sized to reach the exact count.
3. **Randomness.** A seeded random generator (`java.util.SplittableRandom`). The same seed
   and the same input give the same output, byte for byte. It uses no random UUIDs, no
   current time and no hash iteration order.
4. **Command line.** For example `--seed 42 --count 50000 --out <directory>`. A different
   seed or count makes a new dataset. A new spec file adds a new kind of part.
5. **Output.** Gzipped CSV files, committed to the repository and loaded on first start.
   A test regenerates the data and compares it with the committed files.
6. **Golden SKUs.** A few groups are planted by hand, so the relevance tests have known
   expected results.

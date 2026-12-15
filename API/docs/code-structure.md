# Code structure of the API

Rules for the Java packages under `com.example.partsearch`. Follow them for new code and for
moves. Update the package table in the [API README](../README.md) in the same commit.

- **Layers by role, and calls go down.** (No test checks the package rules: they are kept by review.) `controller`, then `service`, then `postgres` or
  `elasticsearch`. A store package never imports a service.
- **A package holds one kind of thing.** Do not mix classes that do work with the data they pass
  around. Put the data and the exceptions in subpackages. The classes that do the work stay at
  the top of their layer.
- **One name for one meaning, in every layer:**
  - `dto`: data passed in or out of the layer (requests, responses, results).
  - `entity`: something that is stored (a JPA entity, an index document).
  - `exception`: the exceptions the layer throws.
  - `advice`: error handling that applies to every endpoint.
  - `config`: application-wide setup, not tied to one layer.
- **Split a large layer by job**, as `elasticsearch` is split into `index` (writing) and `search`
  (reading). A subpackage may use its sibling in one direction only. Never in both.
- **A one-class package is fine** when its name states a role. Do not create a package for a
  single class with no role name.
- **Visibility.** Package-private does not reach a parent or a child package. A class that must
  cross a package line is `public`. Keep its members package-private if nothing else needs them.
- **Import order.** In four blocks with a blank line between them: this project (`com.example`),
  the JDK (`java`, `javax`), the libraries, then static imports. Sort each block by name. Do not
  use star imports. [.editorconfig](../.editorconfig) sets this for IntelliJ.
- **Move, do not rewrite.** A restructure is a pure move (`git mv`): no behavior change, and the
  OpenAPI file and frontend types must not change. Run the full suite before the commit.

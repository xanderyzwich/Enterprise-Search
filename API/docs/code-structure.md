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

## Layout of the code

- **Streams.** When a chain has two or more calls after `stream()`, write each call on its own
  line, with a double indent. A chain with one call stays on one line.
- **Conditions.** Put a condition with several tests into a named `boolean` before the `if`. The
  name says what is true (`retryCanWork`, `hasPriceRange`). Keep a test lazy when it has a side
  effect: the seed generator draws a random number only when there is a next generation, so the
  seed data does not change.
- **Blank lines.** A chunk is a declaration together with the code that uses it. Put one blank
  line between chunks, not inside one. Declarations that sit next to each other are one block: no
  blank lines between them. When a block holds both native types (primitives, their boxes and
  `String`) and objects, keep each group together and separate the groups only if they do not
  depend on each other.
- **Long signatures.** When the parameters of a method take several lines, put one blank line
  between the signature and the first statement.
- **Named tests in a ternary.** Do not put a chain of tests in front of `?`. Name it first
  (`hasVehicleData`, `noSortGiven`), then use the name.
- **Helper methods.** When a lambda or a long call needs a comment to be understood, move it to a
  private method with a name that says what it makes (`toItem`, `fitmentSource`, `request`).

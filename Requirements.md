# Enterprise Retail Search — Proof of Concept (POC)

Technical interview / take-home exercise. Source: the original exercise document, which is kept locally and is not in the repository.
This file is a restructuring of that document for reference. The company name is replaced with `[REDACTED]`.

## 1. Objective

Design and implement a working retail product search POC using a catalog of
**50,000 unique SKUs**. Use synthetic or publicly available, appropriately licensed
product data. Demonstrate relevant search results and a usable search experience.

## 2. Required architecture

| Tier | Requirement |
|---|---|
| Front end | Single-page application built with React or another modern front-end framework, providing a search interface and product results. |
| Middleware | API layer that accepts search requests, interacts with the back end and returns results to the front end. |
| Back end | A database or search engine of your choice, such as PostgreSQL, Elasticsearch or Apache Solr. **Elasticsearch is a plus.** |

## 3. Search capabilities and scope

Implement a working product search. Additional capabilities are your choice, for example:

- keyword search
- semantic search
- vector search
- hybrid search
- type-ahead / autocomplete
- filtering
- ranking
- creative product and part-result presentation

Large language models (LLMs) and AI tools are permitted but not required.

**Out of scope:** shopping cart, checkout, payments, order fulfillment and other retail
transaction workflows.

**Deployment:** cloud deployment is optional; deployment on Google Cloud Platform (GCP)
is a plus. A locally runnable solution is acceptable.

## 4. Deliverables and evaluation

### Deliverables

- A runnable POC
- Source code
- A brief README covering:
  - setup instructions
  - architecture
  - sample queries
  - key technical decisions
- Be prepared to demonstrate the solution and discuss trade-offs.

### Evaluation criteria

Functionality, search relevance, architecture, code quality and your reasoning —
**not the number of optional features implemented.**

## 5. Interview-only disclaimer

This is a hypothetical exercise solely for technical interview evaluation. It is not a
request to build a solution for [REDACTED], does not represent or describe any existing
[REDACTED] system or initiative, and is not intended for production or business use.
**Do not use any proprietary company data, code, documents or confidential information.**

---

## Working notes (not part of the original document)

Decisions and assumptions from design discussion, 2026-12-11. These are not requirements.

- **Domain:** auto parts, synthetic data only, invented brand names and part numbers.
- **Stack leaning:** Spring Boot (JPA/Hibernate) API, Nuxt in SPA mode (`ssr: false`),
  Postgres as system of record, Elasticsearch as the search index.
- **Search pattern:** search returns ids, then hydrate full detail from the database in
  one batched query, preserving search order and skipping missing rows.
- **Priority:** relevance over feature count. Plan an evaluation set (about 20 queries
  with expected top SKUs) and report rank of the expected result.
- **Optional/stretch:** hybrid or vector search, only after lexical search is measured.
- **Open questions (answered 2026-12-15):** the system is built beforehand and demonstrated
  from the owner's machine, with no cloud deployment. Hybrid search is not in scope.

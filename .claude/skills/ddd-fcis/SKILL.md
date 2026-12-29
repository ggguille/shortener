---
name: ddd-fcis
description: Use whenever you design, plan, write or review code in this repo - modelling a feature, writing design.md, splitting tasks, adding a class or reviewing a PR. Enforces Domain-Driven Design, functional core / imperative shell and test-first placement for Java 25 + Quarkus.
---

# DDD + Functional Core / Imperative Shell

This repo follows three rules at once. Superpowers enforces the TDD cycle (RED, GREEN, REFACTOR);
this skill says WHERE code and tests go and HOW the domain is modelled. OpenSpec holds WHAT we build.

## 1. Domain-Driven Design

- **Bounded contexts are top-level packages**: `com.ggguille.<app>.<context>`. Each one has its own
  OpenSpec capability in `openspec/specs/<context>/spec.md` and its own glossary section.
- **Ubiquitous language**: class, method and test names use the terms in `docs/glossary.md`. If a
  spec or a conversation introduces a new domain term, add it to the glossary in the same change.
  Never invent a synonym for an existing term.
- **Building blocks**:
  - Value objects: Java `record`s that validate in the compact constructor and are always valid
    once built (`ShortCode`, `TargetUrl`). No setters, no nulls.
  - Entities / aggregates: `record`s with an identity; state changes return a NEW instance.
  - Domain events: `record`s in past tense (`LinkCreated`, `LinkDisabled`), grouped under a
    `sealed interface <Context>Event`.
  - Domain errors: a `sealed interface` of rejection records, returned as values (see section 2),
    not exceptions, for expected business failures.
- Aggregates reference other aggregates by id only. One transaction = one aggregate.
- Contexts talk through events or application services, never by importing another context's
  `domain` package.

## 2. Functional core, imperative shell

```
<context>/
  domain/        CORE: pure functions + immutable data. No I/O, no framework.
  application/   SHELL (thin): use cases. Load -> call core -> persist/publish. No business rules.
  ports/         Interfaces the shell needs (repositories, clock, id generator, event publisher).
  adapters/      SHELL: Azure Functions (@FunctionName), Table Storage, queues, HTTP mapping.
```

Rules for `domain/`:
- Only `java.*` imports. Forbidden: `io.quarkus`, `jakarta`, `com.azure`, `com.microsoft`,
  logging, `java.time.Clock.systemUTC()`, `SecureRandom`, `UUID.randomUUID()`, `System.*`.
- Every decision is a function `(current state, command, inputs) -> result`. Time, random values
  and generated ids are **parameters** produced by the shell, never fetched inside the core.
- Return `Result`-style values: a `sealed interface` with success and rejection records, handled
  with pattern-matching `switch`. Throw only for programmer errors (broken invariants).
- No mutable fields, no static state, no `void` methods that change things.

Rules for the shell (`application/`, `adapters/`):
- No `if` about business rules. If you are tempted to write one, move it to the core.
- Use cases follow the same shape: read via ports, call one core function, write via ports,
  map the result to a response. Keep them short enough to read at a glance.
- Adapters translate only: HTTP/queue/table formats <-> domain types. Validation of external
  input happens by building value objects at the boundary.

## 3. Where tests go (test-first, always)

| Layer | Test type | Tools | Share |
|---|---|---|---|
| `domain/` | Unit, pure, no mocks, fast. One test class per core function or value object. | JUnit 5, AssertJ, jqwik for properties | Most tests |
| `application/` | Use case with in-memory fakes of the ports (no mocking framework). | JUnit 5 | Some |
| `adapters/` | Integration against real infrastructure emulators. | `@QuarkusTest`, Testcontainers + Azurite | Few |
| Architecture | Enforces this skill. | ArchUnit | 1 class |

- Each OpenSpec scenario (WHEN/THEN) maps to at least one test whose name says the scenario.
- Write the core test first. Reach the shell only after the core function exists and is green.
- Never mock domain types. If a domain test needs a mock, the design is wrong: push the side
  effect out to the shell.

The ArchUnit test (`src/test/java/.../ArchitectureTest.java`) must check at least:
- classes in `..domain..` depend only on `java..` and other `..domain..` classes of the same context;
- `..domain..` classes are records, sealed interfaces, enums or final utility classes;
- `..adapters..` are not accessed from `..domain..` or `..application..`;
- no package of one context imports `..domain..` of another context;
- `..domain..` classes never obtain time, randomness or environment themselves: no `now()` of
  `java.time`, `Clock.system*`, `Clock.tickMillis/tickSeconds/tickMinutes`, `new Date()`,
  `UUID.randomUUID`, `Math.random`, `StrictMath.random`, `Collections.shuffle(list)`, `Random`,
  `SecureRandom`, `ThreadLocalRandom`, `SplittableRandom`, `RandomGenerator`,
  `RandomGeneratorFactory`, `System` or `Runtime`. The shell passes those values as parameters.

## 4. How this plugs into the workflow

- **/openspec-propose** (design.md) must contain two fixed sections: `## Domain model` (aggregates,
  value objects, events, glossary changes) and `## Core / shell split` (which pure functions are
  added or changed, which ports and adapters).
- **Superpowers writing-plans**: order tasks core-first: value objects -> core functions ->
  use case with fakes -> adapters -> wiring. Each task starts with its failing test.
- **Superpowers code review**: add this checklist to the review:
  - [ ] No I/O, framework or time/random calls in `domain/`.
  - [ ] Business rules live only in `domain/`; shell has no business `if`.
  - [ ] Names match `docs/glossary.md`; new terms were added.
  - [ ] Every new scenario has a test; domain tests use no mocks.
  - [ ] ArchUnit test still passes and was not weakened.

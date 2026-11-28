# 5. A vertical serves gRPC by default, REST when asked

Date: 2026-11-28. Status: accepted. Owner: Pyahu (Terson Rigaud).

## Context

The generator gave every service a REST API with an OpenAPI contract. The gRPC guide said to keep REST for
browsers and partners, and nothing in the generator or the fixtures served gRPC. Pyahu's own platform serves gRPC
to its Next.js apps and between its services, and it shows what goes wrong without a reference: contract checks
configured and never run, generated code copied between apps, errors that are only text, reflection open without
a token, a shared key between services and probes that only open a TCP socket.

Large platforms use gRPC as the default for what their own services call: Netflix's CNCF case study says all new
Java development starts with a gRPC-enabled application, Spotify moved its services to gRPC and Google designs its
APIs in Protocol Buffers. A browser cannot call gRPC by itself, but with a Next.js server in front it does not have
to: the server calls the services and keeps the tokens, the backend for frontend pattern that RFC 10017 ranks first.

## Decision

- **Each vertical picks the APIs it serves: gRPC, REST or both, gRPC by default** (`verticals=name:architecture:
  database:api`). The guides say why: gRPC for callers inside the platform, REST for callers outside it.
- **REST beside gRPC is a second adapter with its own OpenAPI contract**, over the same use case. Spring gRPC cannot
  serve JSON from the `.proto` files yet (spring-grpc issue 339) and a transcoding proxy depends on the cluster, so
  neither is generated.
- **A gRPC contract is a contract project** with its `.proto` files in `src/main/proto` and a `buf.yaml`: Buf's
  default lint, the `FILE` breaking check, both run in CI with `buf format`. The jar carries the files and the
  generated stubs.
- **The service gets what the gRPC guide asks for**: with OIDC, one interceptor with a rule per method that keeps
  the health service open and denies the rest; named liveness and readiness checks, reflection off, connections
  that move between pods and a headless Service. The fixture's tests prove the rules, the error details and the
  deadline.
- **The new pins are a new baseline**, v0.1-b4: the protobuf Gradle plugin, and Spring gRPC, gRPC Java and Protocol
  Buffers at the versions Spring Boot 4.2.0 manages.
- **A project with one service stays REST** until the generator page offers the choice; then gRPC becomes its
  default too, in a release of its own with an upgrade note. Done in v0.1-b6, see
  [ADR 0006](0006-one-service-grpc-by-default.md).

## Consequences

- The fixture has a vertical with gRPC only and one with both; the Start workflow builds a monorepo with a REST
  vertical, a vertical with both and a gRPC vertical without login.
- The quality report's package gate requires the OpenAPI validation only where there is an OpenAPI contract; a
  Protobuf contract has none.
- Calls between verticals over gRPC need the token decision of ADR 0004 before the fixture shows one.
- The recommended path in Start here still describes a REST service until the single-service option changes (ADR
  0006).

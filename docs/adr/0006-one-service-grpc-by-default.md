# 6. A project of one service serves gRPC by default too

Date: 2026-11-28. Status: accepted. Owner: Pyahu (Terson Rigaud).

## Context

ADR 0005 made gRPC the default API of a vertical and kept a project of one service on REST until the generator page
offered the choice. The guides already say gRPC for what your own services and frontends call and REST for callers
outside the platform (gRPC services guide, step 1). A project of one service that kept REST by default would teach
the opposite of its own guides, and its Next.js frontend would keep a REST client while the frontend guide says to
call the service over gRPC from the Next.js server.

## Decision

- **A project of one service takes `api=grpc`, `rest` or `grpc+rest`, gRPC by default.** start.pyahu.io shows the
  two boxes with gRPC ticked, as it does for each vertical.
- **The contract sits in the project**: `.proto` files in `src/main/proto`, `buf.yaml` at the root, and the generated
  classes in `<group>.api.<name>.v1`, outside the application's packages as in a monorepo, so the configuration and
  every capability may use them. CI runs `buf lint`, `buf format` and `buf breaking` against the commit a change
  starts from.
- **The Next.js frontend calls gRPC when the service serves it.** It gets one Connect transport with a timeout and the
  tracing interceptor, and `src/gen` already generated, as `buf generate` with the pinned `protoc-gen-es` writes it;
  its CI generates it again and fails when the two differ. Without gRPC it keeps the OpenAPI client.
- **REST keeps its own adapter and contract** beside gRPC, as in ADR 0005.
- **The Initializer's own service keeps REST** (`api: rest` in `drift.yaml`): its callers are outside the platform.
- **The single-hexagonal fixture keeps REST.** It proves the REST guides; the monorepo fixture proves the gRPC ones,
  and the Start workflow builds and runs the gRPC projects of one service.

## Consequences

- The Start workflow builds the 16 combinations with gRPC and three more with REST or both APIs.
- A project generated before this release keeps working; nothing in it has to change.
- Spring Boot's protobuf integration leaves the version of `protoc` empty with protobuf Gradle plugin 0.10.1, so the
  build names `protoc` and the gRPC generator at the versions of the libraries Spring Boot manages, as the monorepo's
  contract projects already did.

# 7. Generated projects start their local dependencies with the Pyahu CLI

Date: 2026-11-29. Status: accepted. Owner: Pyahu (Terson Rigaud).

## Context

Until v0.1-b6 every generated project ran its local dependencies with Spring Boot's Docker Compose support: a
`compose.yml` per service, the database's single superuser for the app, a mock identity provider over HTTP and
Grafana on port 3000. The guides ask for something else in production: two database roles (database guide, step 4),
a real OIDC provider over HTTPS whose tokens carry the API's audience (security guide, step 1), and the same
configuration keys everywhere (local development guide). A monorepo needed one Compose file per vertical, a shared
`platform.compose.yaml` and a lifecycle setting so verticals did not stop each other's containers.

Teams that deploy to Kubernetes often run their local environment in a local cluster from one file in the
repository, with k3d, Tilt, Skaffold or DevSpace. The Pyahu CLI (https://cli.pyahu.io, MIT, made by the same
authors) does that for the dependencies: from `pyahu.yaml` it runs PostgreSQL, ZITADEL and Grafana LGTM in a k3d
cluster, with certificates of a local CA. Since 0.17.0 it seeds each database with its own script, provisions
ZITADEL projects, apps and users, and writes the trust files and a frontend's env file.

## Decision

- **`local=pyahu` by default.** A project gets `pyahu.yaml` with what it uses: PostgreSQL with the production image,
  its database seeded by `db/roles.sql`; ZITADEL with a project named after the service, an app for the frontend or
  for `pyahu token`, and the user `developer`; Grafana LGTM. The ZITADEL version and the CLI version are baseline
  pins. `bootRun` connects as `<name>_app`, migrates as `<name>_migrator`, sends OTLP to `localhost:4318` and, with
  OIDC, trusts the local CA through the trust store `pyahu up` writes. The service and the frontend keep running on
  the laptop, so devtools still restarts them in seconds.
- **`local=compose` for one service** keeps what v0.1-b6 generated.
- **A monorepo always uses the Pyahu CLI**: one root `pyahu.yaml` with a database per vertical that has one and one
  ZITADEL project named after the platform, the audience every vertical accepts. The service convention plugin
  passes the OTLP endpoint and the trust store to each vertical's `bootRun`.
- **Production never needs the CLI.** Images, manifests, CI and the tests (Testcontainers) do not use it. The why page
  says so and names the CLI as ours.
- **The Initializer's own service gets no `pyahu.yaml`**: it has no database and no login (`drift.yaml`).

## Consequences

- The laptop runs the production's database roles and a real identity provider over HTTPS; a mock no longer hides
  an audience, redirect URI or certificate problem.
- A developer installs the Pyahu CLI and k3d needs Docker; a laptop where k3d cannot run uses `local=compose`.
- The app itself runs over plain HTTP on the laptop, so its Secure cookies and HTTPS redirects are checked in a
  cluster.
- The Start workflow builds the 16 combinations with the CLI and two with Docker Compose, and its `local-stack` job
  runs `pyahu up`, `bootRun` and the frontend of a generated project: database roles, a ZITADEL token over gRPC and
  a sign-in through the frontend.
- A project generated before this release keeps working with Docker Compose; nothing in it has to change.

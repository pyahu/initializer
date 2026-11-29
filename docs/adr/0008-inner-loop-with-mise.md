# 8. Generated projects run their inner loop with mise tasks

Date: 2026-11-29. Status: accepted. Owner: Pyahu (Terson Rigaud).

## Context

Since v0.1-b7 a generated project starts its dependencies with `pyahu up` and runs on the laptop (ADR 0007). A
service with a database, a login and a frontend still needed four terminals: the stack, `bootRun`, a compiler for
devtools outside the IDE and `next dev`. A monorepo needed one more per vertical, and nothing said how to attach a
debugger to several verticals at once, since Gradle's `--debug-jvm` gives each the same port and waits for it.

Two ways were weighed:

- **A tool that runs the services in the local cluster**, such as Tilt or Skaffold, which rebuild an image or sync
  files into a running pod on every change. Skaffold's repository is archived on 29 January 2027. Tilt is maintained,
  but the owner found it unstable, and every redeploy filled the disk: the production Dockerfile trains an AOT cache
  in the runtime stage, so each code change gives a new layer of hundreds of MB, and without a registry each image
  is copied whole into the cluster. A review by a second model reached the same conclusion: the host loop first.
- **Tasks in the repository**, which start the same processes a person starts by hand. mise runs tasks in parallel,
  labels each line with its task, waits for the tasks one depends on and stops the others on Ctrl-C or on a failure.
  The Pyahu Toolchain (https://toolchain.pyahu.io) already installs the community's tools with mise, from shared
  profiles, so a project file would only add tasks.

Measured on the monorepo fixture and on a generated project with PostgreSQL, OIDC and Next.js: both verticals ready
26 seconds after `mise run dev` with the stack up; a saved change answered by the restarted service 2.6 seconds
later, 4.1 seconds through gRPC with a ZITADEL token; `jdb` attached to the debug port of a running vertical; Ctrl-C
freed every port within two seconds, Next.js included.

## Decision

- **Every project gets `mise.toml`** with its tasks: `dev`, `run`, `compile`, `compile:watch` and `check`; with the
  Pyahu CLI `deps:up`, `deps:down`, `deps:status` and, with OIDC, `token`; with a frontend `web` and `web:install`.
  A monorepo also gets `run:<vertical>` and `dev:<vertical>` for each vertical. `dev` depends on `run` and
  `compile:watch` (and `web`), which depend on `deps:up` and `compile`, so the stack and one compile come first and
  the two Gradle processes never compile at the same time.
- **The file holds no `[tools]`.** Java, Node, the Pyahu CLI and k3d come from the Pyahu Toolchain's `java`, `node`
  and `cloud` profiles. The baseline pins mise itself, which `mise.toml` takes as `min_version` and the Start
  workflow runs.
- **Tasks call Gradle, npm or the Pyahu CLI** and hold no logic, so every command still works without mise.
- **`bootRun` always opens a debug port** on `localhost`, as a server that never suspends: 5005 for one service,
  the HTTP port plus 3 for a vertical. It also prints the console as text (below).
- **No Tilt, Skaffold or DevSpace** in a generated project. Running a service in the local cluster stays the rare
  check of manifests (local development guide, step 11).
- **The Initializer's own service gets no `mise.toml`** (`drift.yaml`): it runs alone with `./gradlew :start:bootRun`.

## Consequences

- One command starts the loop, and one attaches the debugger, for one service or a whole platform.
- A developer installs mise and the toolchain profiles, and runs `mise trust` once per repository.
- The console of `bootRun` prints text: `logback-spring.xml` has a structured and a text console appender and picks
  one by `app.logs.console`, `structured` by default, which `bootRun` sets to `text`. Spring Boot has no value of
  `logging.structured.format.console` that turns the structured format off from the environment. Every other
  environment, the tests included, keeps the JSON, and Grafana LGTM gets each line over OTLP either way.
- A change to a build file or a contract needs `dev` to start again; the running Gradle processes do not reread it.
- Adding a vertical by hand adds its two tasks to `mise.toml`.
- The Start workflow's `local-stack` job runs `mise run dev` on the runner, saves a change to the gRPC service and
  waits for the new answer, then checks that Ctrl-C freed the ports.
- Running a service in the local cluster came in v0.1-b9, below.

## Addendum, v0.1-b9: the service in the local cluster

`mise run cluster:deploy` runs the service in the cluster of `pyahu up`, in the stack's namespace, with a `local`
overlay of its own manifests applied by `deploy/apply.sh`. It builds a small image from the jar `bootJar` built, in
the production image's layers on the same JRE and user but without the AOT cache, pushes it under a new tag to a
registry next to the cluster and removes the earlier local tags, so only the application layer moves and the disk does
not fill. The Pyahu CLI 0.18.0 runs that registry (`cluster.registry`), makes every ingress host such as
`zitadel.localhost` resolve inside the cluster through a CoreDNS rewrite, puts `truststore.p12` in the CA ConfigMap,
and creates the role Secrets from literal values. The frontend stays on the laptop.

Measured on a generated project with PostgreSQL and OIDC: the first deploy took 24 seconds and one after a code change
22, Gradle build, image, push, migration Job and rollout included; the service in the cluster connected as its
runtime role, refused a call without a token and accepted one from ZITADEL, whose keys it fetched from
`https://zitadel.localhost` inside the cluster. Before the CLI change, a pod could not resolve that host at all. The
Start workflow's `local-stack` job runs the same task.

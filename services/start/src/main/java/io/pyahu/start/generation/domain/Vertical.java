package io.pyahu.start.generation.domain;

import static java.util.Objects.requireNonNull;

import java.util.Set;

/**
 * One vertical of a monorepo, in {@code verticals/<name>/}: its service in {@code service/}, its contract project in
 * {@code api/}. Each vertical picks its own architecture, database and the APIs it exposes.
 *
 * @param api gRPC, REST or both (gRPC services guide, step 1)
 * @param port its local HTTP port, so several run side by side; management listens on the next one and gRPC on the
 *     one after
 */
public record Vertical(String name, Architecture architecture, Database database, Set<Api> api, int port) {

    public Vertical {
        requireNonNull(name, "name");
        requireNonNull(architecture, "architecture");
        requireNonNull(database, "database");
        requireNonNull(api, "api");
        api = Set.copyOf(api);
    }

    /** Its local gRPC port. */
    public int grpcPort() {
        return port + 2;
    }

    /** Its local debug port (local development guide, step 9). */
    public int debugPort() {
        return port + 3;
    }
}

package io.pyahu.start.generation.domain;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * How a service exposes its API (gRPC services guide, step 1): gRPC by default, for what the platform's own services
 * and frontends call, and REST beside it for callers outside the platform.
 */
public enum Api implements Choice {
    GRPC("grpc", "gRPC"),
    REST("rest", "REST");

    /** What a vertical exposes when nothing is asked for. */
    public static final Set<Api> DEFAULT = EnumSet.of(GRPC);

    private final String id;
    private final String title;

    Api(String id, String title) {
        this.id = id;
        this.title = title;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String title() {
        return title;
    }

    /**
     * Reads {@code grpc}, {@code rest} or both joined by {@code +}, in any order; empty when a part is unknown. A form
     * or a query string turns an unescaped {@code +} into a space, so a space joins them too.
     */
    public static Optional<Set<Api>> parse(String value) {
        Set<Api> apis = EnumSet.noneOf(Api.class);
        for (String part : value.split("[+ ]", -1)) {
            Optional<Api> api = Choice.of(Api.class, part);
            if (api.isEmpty()) {
                return Optional.empty();
            }
            apis.add(api.orElseThrow());
        }
        return Optional.of(apis);
    }

    /** The ids in a fixed order, gRPC first, as the checklist filters and the spec list them. */
    public static List<String> ids(Set<Api> apis) {
        List<String> ids = new ArrayList<>();
        for (Api api : values()) {
            if (apis.contains(api)) {
                ids.add(api.id());
            }
        }
        return ids;
    }
}

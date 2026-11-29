package io.pyahu.start.generation.domain;

/**
 * What starts the local dependencies on the laptop (local development guide, steps 2 and 3, ADR 0007): the Pyahu CLI
 * from {@code pyahu.yaml} by default, or Docker Compose next to one service.
 */
public enum LocalStack implements Choice {
    PYAHU("pyahu", "Pyahu CLI"),
    COMPOSE("compose", "Docker Compose");

    public static final LocalStack DEFAULT = PYAHU;

    /** The Pyahu CLI names its cluster after the stack, a DNS label of at most 48 characters. */
    public static final int MAX_STACK_NAME = 48;

    private final String id;
    private final String title;

    LocalStack(String id, String title) {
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
}

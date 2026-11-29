// The orders vertical. The conventions are in build-logic; this file adds what this vertical uses (monorepo
// guide, step 5).
plugins {
    id("platform.service")
}

dependencies {
    implementation(project(":orders-api"))
    implementation(libs.jmolecules.hexagonal.architecture)
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.liquibase)
    implementation(libs.datasource.micrometer.spring.boot)
    runtimeOnly(libs.postgresql)
    implementation(libs.spring.boot.starter.security.oauth2.resource.server)
    implementation(libs.spring.boot.starter.grpc.server)

    testImplementation(libs.jmolecules.archunit)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.junit.jupiter)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.spring.boot.starter.security.oauth2.resource.server.test)
    testImplementation(libs.spring.boot.starter.grpc.server.test)
}

// On the laptop each vertical has its own ports, so several run side by side (monorepo guide, step 8).
// It connects as the runtime role and migrates on start as the migration role: the two roles of production, which
// db/roles.sql creates in the database of pyahu.yaml (database guide, steps 4 and 5).
// gRPC listens on its own port, with reflection on so grpcurl can list the methods (gRPC services guide, step 8).
tasks.bootRun {
    // A debugger attaches on localhost:8123 (local development guide, step 9).
    debugOptions { port = 8123 }
    args(
        "--spring.liquibase.enabled=true",
        "--server.port=8120",
        "--management.server.port=8121",
        "--spring.grpc.server.port=8122",
        "--spring.grpc.server.reflection.enabled=true",
    )
    environment("SPRING_DATASOURCE_USERNAME", "orders_app")
    environment("SPRING_DATASOURCE_PASSWORD", "local")
    environment("SPRING_LIQUIBASE_USER", "orders_migrator")
    environment("SPRING_LIQUIBASE_PASSWORD", "local")
}

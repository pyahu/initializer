// The billing vertical. The conventions are in build-logic; this file adds what this vertical uses (monorepo
// guide, step 5).
plugins {
    id("platform.service")
}

dependencies {
    implementation(project(":billing-api"))
    implementation(libs.spring.boot.starter.security.oauth2.resource.server)
    implementation(libs.spring.boot.starter.grpc.server)

    testImplementation(libs.spring.boot.starter.security.oauth2.resource.server.test)
    testImplementation(libs.spring.boot.starter.grpc.server.test)
}

// On the laptop each vertical has its own ports, so several run side by side (monorepo guide, step 8).
// gRPC listens on its own port, with reflection on so grpcurl can list the methods (gRPC services guide, step 8).
tasks.bootRun {
    // A debugger attaches on localhost:8113 (local development guide, step 9).
    debugOptions { port = 8113 }
    args(
        "--server.port=8110",
        "--management.server.port=8111",
        "--spring.grpc.server.port=8112",
        "--spring.grpc.server.reflection.enabled=true",
    )
}

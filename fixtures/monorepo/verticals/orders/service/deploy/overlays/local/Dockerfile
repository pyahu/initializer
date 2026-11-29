# syntax=docker/dockerfile:1
#
# The image of the local cluster (local development guide, step 11): the jar ./gradlew bootJar built on the laptop,
# in the layers of the production image, on the same JRE and user, without the AOT cache. A change to the code
# rebuilds and pushes the application layer only. CI builds and scans the production image from ../../../Dockerfile.
FROM eclipse-temurin:25.0.5.1_2-jre-noble@sha256:2ec98aa522c472deadfd2b7c5b39bca680e33ef522a53a72f10789bdf89a6bb5
RUN groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --home-dir /nonexistent --shell /usr/sbin/nologin app
WORKDIR /app
COPY dependencies/ ./
COPY spring-boot-loader/ ./
COPY snapshot-dependencies/ ./
COPY application/ ./
USER 10001:10001
EXPOSE 8080 8081 9090
ENTRYPOINT ["java", "-XX:+UseG1GC", "-XX:ErrorFile=/tmp/hs_err_pid%p.log", "-jar", "/app/application.jar"]

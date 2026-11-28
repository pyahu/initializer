package io.pyahu.fixture.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.grpc.Context;
import io.grpc.Deadline;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import io.pyahu.fixture.api.billing.v1.PingRequest;
import io.pyahu.fixture.api.billing.v1.PingResponse;
import io.pyahu.fixture.api.billing.v1.PingServiceGrpc;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.ssl.SslAutoConfiguration;
import org.springframework.boot.grpc.client.autoconfigure.CompositeChannelFactoryAutoConfiguration;
import org.springframework.boot.grpc.client.autoconfigure.GrpcClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.grpc.client.GrpcChannelFactory;

/**
 * Deadlines, gRPC services guide, step 5: over a real connection, a channel's default.deadline ends a slow call with
 * DEADLINE_EXCEEDED at the deadline, not when the server answers, and the server sees the deadline the client set.
 * A first call warms up both sides, so a slow machine spends the deadline on the slow call and not on connecting or
 * loading classes.
 */
class GrpcDeadlineTest {

    @Test
    void aSlowCallEndsAtTheChannelsDefaultDeadline() throws Exception {
        AtomicReference<Deadline> seenByTheServer = new AtomicReference<>();
        CountDownLatch called = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        Server server = ServerBuilder.forPort(0)
                .addService(new PingServiceGrpc.PingServiceImplBase() {
                    @Override
                    public void ping(PingRequest request, StreamObserver<PingResponse> responses) {
                        if (calls.getAndIncrement() == 0) {
                            responses.onNext(PingResponse.getDefaultInstance());
                            responses.onCompleted();
                            return;
                        }
                        seenByTheServer.set(Context.current().getDeadline());
                        called.countDown();
                        try {
                            Thread.sleep(3_000);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        responses.onNext(PingResponse.getDefaultInstance());
                        responses.onCompleted();
                    }
                })
                .build()
                .start();
        try {
            new ApplicationContextRunner()
                    .withConfiguration(AutoConfigurations.of(
                            SslAutoConfiguration.class,
                            GrpcClientAutoConfiguration.class,
                            CompositeChannelFactoryAutoConfiguration.class))
                    .withPropertyValues(
                            "spring.grpc.client.channel.slow.target=static://localhost:" + server.getPort(),
                            "spring.grpc.client.channel.slow.default.deadline=500ms")
                    .run(context -> {
                        ManagedChannel channel =
                                context.getBean(GrpcChannelFactory.class).createChannel("slow");
                        PingServiceGrpc.newBlockingStub(channel)
                                .withDeadlineAfter(30, TimeUnit.SECONDS)
                                .ping(PingRequest.getDefaultInstance());
                        long start = System.nanoTime();

                        assertThatThrownBy(() ->
                                        PingServiceGrpc.newBlockingStub(channel).ping(PingRequest.getDefaultInstance()))
                                .isInstanceOfSatisfying(
                                        StatusRuntimeException.class,
                                        e -> assertThat(e.getStatus().getCode())
                                                .isEqualTo(Status.Code.DEADLINE_EXCEEDED));
                        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(2_000));
                        assertThat(called.await(5, TimeUnit.SECONDS)).isTrue();
                        assertThat(seenByTheServer.get()).isNotNull();
                        channel.shutdownNow();
                    });
        } finally {
            server.shutdownNow();
        }
    }
}

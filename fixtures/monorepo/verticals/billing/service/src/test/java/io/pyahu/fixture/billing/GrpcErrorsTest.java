package io.pyahu.fixture.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.protobuf.Any;
import com.google.rpc.Code;
import com.google.rpc.ErrorInfo;
import io.grpc.BindableService;
import io.grpc.ManagedChannel;
import io.grpc.Server;
import io.grpc.ServerInterceptors;
import io.grpc.Status;
import io.grpc.StatusException;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.protobuf.StatusProto;
import io.grpc.stub.StreamObserver;
import io.pyahu.fixture.api.billing.v1.PingRequest;
import io.pyahu.fixture.api.billing.v1.PingResponse;
import io.pyahu.fixture.api.billing.v1.PingServiceGrpc;
import java.io.IOException;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.grpc.server.exception.GrpcExceptionHandler;
import org.springframework.grpc.server.exception.GrpcExceptionHandlerInterceptor;

/**
 * The error mapping of the gRPC services guide, step 6, through Spring gRPC's own exception interceptor: the handler
 * of the guide turns a domain exception into a status whose ErrorInfo reason the client reads back, and an exception
 * no handler knows ends as UNKNOWN without its message.
 */
class GrpcErrorsTest {

    static final class OrderAlreadyShipped extends RuntimeException {
        OrderAlreadyShipped() {
            super("order 42, warehouse row 7");
        }
    }

    /** The handler as the guide writes it. */
    static final class OrderErrors implements GrpcExceptionHandler {

        @Override
        public @Nullable StatusException handleException(Throwable exception) {
            if (exception instanceof OrderAlreadyShipped) {
                return StatusProto.toStatusException(com.google.rpc.Status.newBuilder()
                        .setCode(Code.FAILED_PRECONDITION_VALUE)
                        .setMessage("Order 42 has already shipped")
                        .addDetails(Any.pack(ErrorInfo.newBuilder()
                                .setReason("ORDER_ALREADY_SHIPPED")
                                .setDomain("orders.shop.example.com")
                                .build()))
                        .build());
            }
            return null;
        }
    }

    private @Nullable Server server;
    private @Nullable ManagedChannel channel;

    private PingServiceGrpc.PingServiceBlockingStub failingWith(RuntimeException failure) throws IOException {
        String name = InProcessServerBuilder.generateName();
        BindableService failing = new PingServiceGrpc.PingServiceImplBase() {
            @Override
            public void ping(PingRequest request, StreamObserver<PingResponse> responses) {
                throw failure;
            }
        };
        server = InProcessServerBuilder.forName(name)
                .directExecutor()
                .addService(
                        ServerInterceptors.intercept(failing, new GrpcExceptionHandlerInterceptor(new OrderErrors())))
                .build()
                .start();
        channel = InProcessChannelBuilder.forName(name).directExecutor().build();
        return PingServiceGrpc.newBlockingStub(channel);
    }

    @AfterEach
    void stop() {
        if (channel != null) {
            channel.shutdownNow();
        }
        if (server != null) {
            server.shutdownNow();
        }
    }

    @Test
    void aKnownExceptionReachesTheClientWithItsReason() throws IOException {
        PingServiceGrpc.PingServiceBlockingStub stub = failingWith(new OrderAlreadyShipped());

        assertThatThrownBy(() -> stub.ping(PingRequest.getDefaultInstance()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    com.google.rpc.Status status = StatusProto.fromThrowable(e);
                    assertThat(status).isNotNull();
                    assertThat(status.getCode()).isEqualTo(Code.FAILED_PRECONDITION_VALUE);
                    assertThat(status.getMessage()).isEqualTo("Order 42 has already shipped");
                    assertThat(status.getDetailsList())
                            .singleElement()
                            .satisfies(any -> assertThat(
                                            any.unpack(ErrorInfo.class).getReason())
                                    .isEqualTo("ORDER_ALREADY_SHIPPED"));
                });
    }

    @Test
    void anUnknownExceptionEndsAsUnknownWithoutItsMessage() throws IOException {
        PingServiceGrpc.PingServiceBlockingStub stub = failingWith(new IllegalStateException("password=hunter2"));

        assertThatThrownBy(() -> stub.ping(PingRequest.getDefaultInstance()))
                .isInstanceOfSatisfying(StatusRuntimeException.class, e -> {
                    assertThat(e.getStatus().getCode()).isEqualTo(Status.Code.UNKNOWN);
                    assertThat(String.valueOf(e.getStatus().getDescription())).doesNotContain("hunter2");
                });
    }
}

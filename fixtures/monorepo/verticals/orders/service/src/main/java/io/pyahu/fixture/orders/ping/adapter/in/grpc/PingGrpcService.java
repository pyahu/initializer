package io.pyahu.fixture.orders.ping.adapter.in.grpc;

import io.grpc.stub.StreamObserver;
import io.pyahu.fixture.api.orders.v1.PingRequest;
import io.pyahu.fixture.api.orders.v1.PingResponse;
import io.pyahu.fixture.api.orders.v1.PingServiceGrpc;
import io.pyahu.fixture.orders.ping.application.port.in.Ping;
import io.pyahu.fixture.orders.ping.domain.Pong;
import org.springframework.grpc.server.service.GrpcService;

/** Implements the generated base class and maps the domain answer to the contract's message (gRPC services guide). */
@GrpcService
class PingGrpcService extends PingServiceGrpc.PingServiceImplBase {

    private final Ping ping;

    PingGrpcService(Ping ping) {
        this.ping = ping;
    }

    @Override
    public void ping(PingRequest request, StreamObserver<PingResponse> responses) {
        Pong pong = ping.ping();
        responses.onNext(PingResponse.newBuilder()
                .setMessage(pong.message())
                .setCount(pong.count())
                .build());
        responses.onCompleted();
    }
}

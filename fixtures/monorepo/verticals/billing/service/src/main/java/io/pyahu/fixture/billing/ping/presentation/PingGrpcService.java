package io.pyahu.fixture.billing.ping.presentation;

import io.grpc.stub.StreamObserver;
import io.pyahu.fixture.api.billing.v1.PingRequest;
import io.pyahu.fixture.api.billing.v1.PingResponse;
import io.pyahu.fixture.api.billing.v1.PingServiceGrpc;
import io.pyahu.fixture.billing.ping.application.AnswerPing;
import io.pyahu.fixture.billing.ping.domain.Pong;
import org.springframework.grpc.server.service.GrpcService;

/** Implements the generated base class and maps the domain answer to the contract's message (gRPC services guide). */
@GrpcService
class PingGrpcService extends PingServiceGrpc.PingServiceImplBase {

    private final AnswerPing answerPing;

    PingGrpcService(AnswerPing answerPing) {
        this.answerPing = answerPing;
    }

    @Override
    public void ping(PingRequest request, StreamObserver<PingResponse> responses) {
        Pong pong = answerPing.ping();
        responses.onNext(PingResponse.newBuilder().setMessage(pong.message()).build());
        responses.onCompleted();
    }
}

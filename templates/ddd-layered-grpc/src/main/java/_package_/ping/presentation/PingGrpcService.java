package [[packageName]].ping.presentation;

import [[grpcPackage]].PingRequest;
import [[grpcPackage]].PingResponse;
import [[grpcPackage]].PingServiceGrpc;
import [[packageName]].ping.application.AnswerPing;
import [[packageName]].ping.domain.Pong;
import io.grpc.stub.StreamObserver;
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
[[^postgres]]
        responses.onNext(PingResponse.newBuilder().setMessage(pong.message()).build());
[[/postgres]]
[[#postgres]]
        responses.onNext(PingResponse.newBuilder()
                .setMessage(pong.message())
                .setCount(pong.count())
                .build());
[[/postgres]]
        responses.onCompleted();
    }
}

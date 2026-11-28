package [[packageName]].ping.adapter.in.grpc;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import [[apiPackage]].v1.PingRequest;
import [[apiPackage]].v1.PingResponse;
import [[packageName]].ping.application.port.in.Ping;
import [[packageName]].ping.domain.Pong;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.Test;

class PingGrpcServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void answersPong() {
        Ping ping = mock(Ping.class);
        given(ping.ping()).willReturn(new Pong("pong"[[#postgres]], 1[[/postgres]]));
        StreamObserver<PingResponse> responses = mock(StreamObserver.class);

        new PingGrpcService(ping).ping(PingRequest.getDefaultInstance(), responses);

[[^postgres]]
        verify(responses).onNext(PingResponse.newBuilder().setMessage("pong").build());
[[/postgres]]
[[#postgres]]
        verify(responses)
                .onNext(PingResponse.newBuilder().setMessage("pong").setCount(1).build());
[[/postgres]]
        verify(responses).onCompleted();
    }
}

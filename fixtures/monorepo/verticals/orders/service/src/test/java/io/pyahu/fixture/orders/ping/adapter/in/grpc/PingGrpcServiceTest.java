package io.pyahu.fixture.orders.ping.adapter.in.grpc;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import io.grpc.stub.StreamObserver;
import io.pyahu.fixture.api.orders.v1.PingRequest;
import io.pyahu.fixture.api.orders.v1.PingResponse;
import io.pyahu.fixture.orders.ping.application.port.in.Ping;
import io.pyahu.fixture.orders.ping.domain.Pong;
import org.junit.jupiter.api.Test;

class PingGrpcServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void answersPong() {
        Ping ping = mock(Ping.class);
        given(ping.ping()).willReturn(new Pong("pong", 1));
        StreamObserver<PingResponse> responses = mock(StreamObserver.class);

        new PingGrpcService(ping).ping(PingRequest.getDefaultInstance(), responses);

        verify(responses)
                .onNext(PingResponse.newBuilder().setMessage("pong").setCount(1).build());
        verify(responses).onCompleted();
    }
}

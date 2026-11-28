package io.pyahu.fixture.billing.ping.presentation;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import io.grpc.stub.StreamObserver;
import io.pyahu.fixture.api.billing.v1.PingRequest;
import io.pyahu.fixture.api.billing.v1.PingResponse;
import io.pyahu.fixture.billing.ping.application.AnswerPing;
import io.pyahu.fixture.billing.ping.domain.Pong;
import org.junit.jupiter.api.Test;

class PingGrpcServiceTest {

    @Test
    @SuppressWarnings("unchecked")
    void answersPong() {
        AnswerPing answerPing = mock(AnswerPing.class);
        given(answerPing.ping()).willReturn(new Pong("pong"));
        StreamObserver<PingResponse> responses = mock(StreamObserver.class);

        new PingGrpcService(answerPing).ping(PingRequest.getDefaultInstance(), responses);

        verify(responses).onNext(PingResponse.newBuilder().setMessage("pong").build());
        verify(responses).onCompleted();
    }
}

package io.pyahu.start.generation.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The descriptors protoc-gen-es 2.17.0 wrote for two rendered sample contracts, with buf generate. */
class SampleProtoTest {

    @Test
    void aServiceWithADatabaseCountsPings() {
        assertThat(SampleProto.descriptor(
                        "com/example/orders/v1/ping_service.proto",
                        "com.example.orders.v1",
                        "com.example.api.orders.v1",
                        true))
                .isEqualTo(
                        "Cihjb20vZXhhbXBsZS9vcmRlcnMvdjEvcGluZ19zZXJ2aWNlLnByb3RvEhVjb20uZXhhbXBsZS5vcmRlcnMudjEiDQoLUGluZ1JlcXVlc3QiLgoMUGluZ1Jlc3BvbnNlEg8KB21lc3NhZ2UYASABKAkSDQoFY291bnQYAiABKAMyXgoLUGluZ1NlcnZpY2USTwoEUGluZxIiLmNvbS5leGFtcGxlLm9yZGVycy52MS5QaW5nUmVxdWVzdBojLmNvbS5leGFtcGxlLm9yZGVycy52MS5QaW5nUmVzcG9uc2VCLwoZY29tLmV4YW1wbGUuYXBpLm9yZGVycy52MUIQUGluZ1NlcnZpY2VQcm90b1ABYgZwcm90bzM");
    }

    @Test
    void aServiceWithoutADatabaseOnlyAnswers() {
        assertThat(SampleProto.descriptor(
                        "org/zeta/platform/services/orderhistory/v1/ping_service.proto",
                        "org.zeta.platform.services.orderhistory.v1",
                        "org.zeta.platform.services.api.orderhistory.v1",
                        false))
                .isEqualTo(
                        "Cj1vcmcvemV0YS9wbGF0Zm9ybS9zZXJ2aWNlcy9vcmRlcmhpc3RvcnkvdjEvcGluZ19zZXJ2aWNlLnByb3RvEipvcmcuemV0YS5wbGF0Zm9ybS5zZXJ2aWNlcy5vcmRlcmhpc3RvcnkudjEiDQoLUGluZ1JlcXVlc3QiHwoMUGluZ1Jlc3BvbnNlEg8KB21lc3NhZ2UYASABKAkyiAEKC1BpbmdTZXJ2aWNlEnkKBFBpbmcSNy5vcmcuemV0YS5wbGF0Zm9ybS5zZXJ2aWNlcy5vcmRlcmhpc3RvcnkudjEuUGluZ1JlcXVlc3QaOC5vcmcuemV0YS5wbGF0Zm9ybS5zZXJ2aWNlcy5vcmRlcmhpc3RvcnkudjEuUGluZ1Jlc3BvbnNlQkQKLm9yZy56ZXRhLnBsYXRmb3JtLnNlcnZpY2VzLmFwaS5vcmRlcmhpc3RvcnkudjFCEFBpbmdTZXJ2aWNlUHJvdG9QAWIGcHJvdG8z");
    }
}

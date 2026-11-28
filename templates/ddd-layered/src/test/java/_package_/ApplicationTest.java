package [[packageName]];

import static org.assertj.core.api.Assertions.assertThat;

import [[packageName]].ping.application.AnswerPing;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
[[#postgres]]
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
[[/postgres]]
[[#grpc]]
import org.springframework.boot.grpc.test.autoconfigure.AutoConfigureTestGrpcTransport;
[[/grpc]]
import org.springframework.boot.test.context.SpringBootTest;
[[#postgres]]
import org.springframework.context.annotation.Import;
[[/postgres]]

[[#postgres]]
/** The whole application on a real PostgreSQL, migrated by the migration role as the Job does it. */
[[/postgres]]
[[^postgres]]
@SpringBootTest
[[/postgres]]
[[#postgres]]
@SpringBootTest(properties = "spring.liquibase.enabled=true")
@Import(Postgres.class)
[[/postgres]]
[[#grpc]]
// In process: the tests of several verticals run at once and would all want port 9090.
@AutoConfigureTestGrpcTransport
[[/grpc]]
@Tag("integration")
class ApplicationTest {

    @Autowired
    AnswerPing answerPing;
[[#postgres]]

    @Autowired
    @Qualifier("migrations")
    HealthIndicator migrations;
[[/postgres]]

    @Test
    void contextStartsAndAnswers() {
        assertThat(answerPing.ping().message()).isEqualTo("pong");
    }
[[#postgres]]

    @Test
    void theDatabaseCountsEveryPing() {
        long first = answerPing.ping().count();
        assertThat(answerPing.ping().count()).isEqualTo(first + 1);
    }

    @Test
    void readinessSeesEveryChangesetApplied() {
        assertThat(migrations.health().getStatus()).isEqualTo(Status.UP);
    }
[[/postgres]]
}

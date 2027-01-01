package catraca.ticketing.infrastructure;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import catraca.ticketing.application.ApplyGatewayAnswers;

/** Only in the web server, so that the seed command does not run it. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnWebApplication
public class GatewayAnswerLoop {

    private final ApplyGatewayAnswers applyGatewayAnswers;

    public GatewayAnswerLoop(ApplyGatewayAnswers applyGatewayAnswers) {
        this.applyGatewayAnswers = applyGatewayAnswers;
    }

    /** Repeats until the queue is empty, so that a long one does not delay anyone. Spring logs a failure and goes on. */
    @Scheduled(fixedDelay = 250)
    public void applyAllDue() {
        boolean mayHaveMore;
        do {
            mayHaveMore = applyGatewayAnswers.execute();
        } while (mayHaveMore);
    }
}

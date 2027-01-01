package catraca.ticketing.infrastructure;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import catraca.ticketing.domain.CardNumber;
import catraca.ticketing.domain.PaymentGateway;
import catraca.ticketing.domain.TicketStatus;

/** The last four digits decide the answer. The delays stay below the limits of the brief, to leave time to apply them. */
@Component
class SimulatedGateway implements PaymentGateway {

    private static final Rule OTHER_CARDS = Rule.fast(TicketStatus.DECLINED);
    private static final Map<String, Rule> RULES = Map.of(
            "0001", Rule.fast(TicketStatus.CONFIRMED),
            "0002", Rule.fast(TicketStatus.DECLINED),
            "0003", Rule.slow(TicketStatus.CONFIRMED),
            "0004", Rule.slow(TicketStatus.DECLINED));

    private final Clock clock;
    private final int speedup;

    SimulatedGateway(Clock clock, @Value("${catraca.gateway.speedup}") int speedup) {
        if (speedup < 1) {
            throw new IllegalArgumentException("The gateway speedup must be at least 1: " + speedup);
        }
        this.clock = clock;
        this.speedup = speedup;
    }

    @Override
    public Answer charge(CardNumber card) {
        Rule rule = RULES.getOrDefault(card.lastFour(), OTHER_CARDS);
        long delay = ThreadLocalRandom.current().nextLong(rule.min().toMillis(), rule.max().toMillis() + 1);
        return new Answer(rule.status(), clock.instant().plus(Duration.ofMillis(delay).dividedBy(speedup)));
    }

    private record Rule(TicketStatus status, Duration min, Duration max) {

        static Rule fast(TicketStatus status) {
            return new Rule(status, Duration.ofSeconds(2), Duration.ofSeconds(4));
        }

        static Rule slow(TicketStatus status) {
            return new Rule(status, Duration.ofSeconds(30), Duration.ofSeconds(38));
        }
    }
}

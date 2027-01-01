package catraca.ticketing.application;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import catraca.ticketing.domain.Tickets;

/** Gives the answer of the gateway to the tickets whose time has come. */
@Service
public class ApplyGatewayAnswers {

    private static final Logger log = LoggerFactory.getLogger(ApplyGatewayAnswers.class);
    private static final int BATCH = 100;

    private final Tickets tickets;
    private final Clock clock;

    public ApplyGatewayAnswers(Tickets tickets, Clock clock) {
        this.tickets = tickets;
        this.clock = clock;
    }

    /** Applies one batch, in its own transaction. @return whether it came full, and so there may be more */
    @Transactional
    public boolean execute() {
        int applied = tickets.applyDueAnswers(clock.instant(), BATCH);
        if (applied > 0) {
            log.info("Gateway answers applied: {}", applied);
        }
        return applied == BATCH;
    }
}

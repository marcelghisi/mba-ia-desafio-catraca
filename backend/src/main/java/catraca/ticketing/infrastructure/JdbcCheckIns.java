package catraca.ticketing.infrastructure;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import catraca.ticketing.domain.CheckIns;
import catraca.ticketing.domain.TicketStatus;
import catraca.ticketing.domain.TypedCode;

/** Never selects the buyer, who may have no account. */
@Repository
class JdbcCheckIns implements CheckIns {

    private final JdbcClient db;

    JdbcCheckIns(JdbcClient db) {
        this.db = db;
    }

    @Override
    public Optional<Candidate> find(UUID eventId, TypedCode code) {
        return db.sql("SELECT id, status, checked_in FROM tickets WHERE code = :code AND event_id = :eventId")
                .param("code", code.value())
                .param("eventId", eventId)
                .query((row, index) -> new Candidate(
                        row.getObject("id", UUID.class),
                        TicketStatus.valueOf(row.getString("status")),
                        row.getBoolean("checked_in")))
                .optional();
    }

    /** The conditions are checked again here, so that the database itself lets each ticket in only once. */
    @Override
    public boolean markUsed(UUID ticketId) {
        return db.sql("""
                UPDATE tickets SET checked_in = true
                WHERE id = :id AND status = 'CONFIRMED' AND checked_in = false
                """)
                .param("id", ticketId)
                .update() == 1;
    }
}

package catraca.ticketing.infrastructure;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import catraca.ticketing.domain.TicketGroups;
import catraca.ticketing.domain.TicketStatus;

/** Only adds up; what each group means is up to the domain. Never selects the buyer, who may have no account. */
@Repository
class JdbcTicketGroups implements TicketGroups {

    private final JdbcClient db;

    JdbcTicketGroups(JdbcClient db) {
        this.db = db;
    }

    @Override
    public List<Group> of(UUID eventId) {
        return db.sql("""
                SELECT status, checked_in, count(*) AS tickets, CAST(sum(price_paid_cents) AS bigint) AS paid_cents
                FROM tickets
                WHERE event_id = :eventId
                GROUP BY status, checked_in
                """)
                .param("eventId", eventId)
                .query((row, index) -> new Group(
                        TicketStatus.valueOf(row.getString("status")),
                        row.getBoolean("checked_in"),
                        row.getLong("tickets"),
                        row.getLong("paid_cents")))
                .list();
    }
}

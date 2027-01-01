package catraca.ticketing.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import catraca.ticketing.domain.Buyer;
import catraca.ticketing.domain.BuyerEmail;
import catraca.ticketing.domain.PaymentGateway;
import catraca.ticketing.domain.Ticket;
import catraca.ticketing.domain.TicketCode;
import catraca.ticketing.domain.TicketStatus;
import catraca.ticketing.domain.Tickets;

@Repository
class JdbcTickets implements Tickets {

    private final JdbcClient db;

    JdbcTickets(JdbcClient db) {
        this.db = db;
    }

    /** The conflict is skipped, not raised, because an error would end the whole transaction of the purchase. */
    @Override
    public boolean add(Ticket ticket) {
        return db.sql("""
                INSERT INTO tickets (id, event_id, buyer_account_id, buyer_email, code, status, price_paid_cents,
                                     checked_in, gateway_answer, gateway_answer_at)
                VALUES (:id, :eventId, :buyerAccount, :buyerEmail, :code, :status, :pricePaidCents, :checkedIn,
                        :answer, :answerAt)
                ON CONFLICT (code) DO NOTHING
                """)
                .param("id", ticket.id())
                .param("eventId", ticket.eventId())
                .param("buyerAccount", ticket.buyer().accountId())
                .param("buyerEmail", ticket.buyer().email() == null ? null : ticket.buyer().email().value())
                .param("code", ticket.code().value())
                .param("status", ticket.status().name())
                .param("pricePaidCents", ticket.pricePaidCents())
                .param("checkedIn", ticket.checkedIn())
                .param("answer", ticket.answer().status().name())
                .param("answerAt", ticket.answer().at().atOffset(ZoneOffset.UTC))
                .update() == 1;
    }

    @Override
    public Optional<Ticket> find(UUID id) {
        return db.sql("SELECT * FROM tickets WHERE id = :id")
                .param("id", id)
                .query(JdbcTickets::toTicket)
                .optional();
    }

    @Override
    public List<WithEvent> boughtBy(Buyer buyer) {
        return db.sql("""
                SELECT t.*, e.name AS event_name
                FROM tickets t JOIN events e ON e.id = t.event_id
                WHERE t.buyer_account_id = :buyer
                ORDER BY t.created_at DESC, t.id
                """)
                .param("buyer", buyer.accountId())
                .query(JdbcTickets::toTicketWithEvent)
                .list();
    }

    /**
     * SKIP LOCKED leaves to others what they are already changing. The status is checked again in the update, which is
     * what protects a ticket cancelled at the same moment.
     */
    @Override
    public int applyDueAnswers(Instant now, int limit) {
        return db.sql("""
                WITH due AS MATERIALIZED (
                    SELECT id FROM tickets
                    WHERE status = 'PENDING' AND gateway_answer_at <= :now
                    ORDER BY gateway_answer_at
                    LIMIT :limit
                    FOR UPDATE SKIP LOCKED
                )
                UPDATE tickets SET status = gateway_answer
                FROM due
                WHERE tickets.id = due.id AND tickets.status = 'PENDING'
                """)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .param("limit", limit)
                .update();
    }

    private static WithEvent toTicketWithEvent(ResultSet row, int index) throws SQLException {
        return new WithEvent(toTicket(row, index), row.getString("event_name"));
    }

    /** The only mapper of a ticket: one that forgets {@code buyer_email} fails with what partners sell. */
    private static Ticket toTicket(ResultSet row, int index) throws SQLException {
        String buyerEmail = row.getString("buyer_email");
        return new Ticket(
                row.getObject("id", UUID.class),
                row.getObject("event_id", UUID.class),
                new Buyer(row.getObject("buyer_account_id", UUID.class),
                        buyerEmail == null ? null : new BuyerEmail(buyerEmail)),
                new TicketCode(row.getString("code")),
                TicketStatus.valueOf(row.getString("status")),
                row.getLong("price_paid_cents"),
                row.getBoolean("checked_in"),
                new PaymentGateway.Answer(
                        TicketStatus.valueOf(row.getString("gateway_answer")),
                        row.getObject("gateway_answer_at", OffsetDateTime.class).toInstant()));
    }
}

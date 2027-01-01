package catraca.support;

import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

/** A ticket written straight to the database, in any situation, that the gateway never changes during a test. */
public record StoredTicket(JdbcClient db, UUID id, String code) {

    /** @param code eight characters that no other ticket has */
    public static StoredTicket add(JdbcClient db, UUID eventId, String code, String status, boolean checkedIn) {
        return add(db, eventId, code, status, checkedIn, 10000);
    }

    public static StoredTicket add(JdbcClient db, UUID eventId, String code, String status, boolean checkedIn,
            long pricePaidCents) {
        UUID id = UUID.randomUUID();
        db.sql("""
                INSERT INTO tickets (id, event_id, buyer_account_id, code, status, price_paid_cents, checked_in,
                                     gateway_answer, gateway_answer_at)
                SELECT :id, :eventId, a.id, :code, :status, :pricePaidCents, :checkedIn, 'CONFIRMED', now() + interval '1 day'
                FROM accounts a WHERE a.email = 'participante1@example.com'
                """)
                .param("id", id).param("eventId", eventId).param("code", code)
                .param("status", status).param("checkedIn", checkedIn)
                .param("pricePaidCents", pricePaidCents)
                .update();
        return new StoredTicket(db, id, code);
    }

    public Map<String, Object> row() {
        return db.sql("SELECT * FROM tickets WHERE id = ?").param(id).query().singleRow();
    }

    public boolean checkedIn() {
        return (boolean) row().get("checked_in");
    }
}

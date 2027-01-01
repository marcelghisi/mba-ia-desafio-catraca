package catraca.ticketing.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import catraca.ticketing.domain.Event;
import catraca.ticketing.domain.EventDetails;
import catraca.ticketing.domain.EventStatus;
import catraca.ticketing.domain.Events;

@Repository
class JdbcEvents implements Events {

    private static final String SELECT =
            "SELECT id, organizer_id, name, starts_at, venue, capacity, price_cents, status FROM events ";

    private final JdbcClient db;

    JdbcEvents(JdbcClient db) {
        this.db = db;
    }

    @Override
    public void add(Event event) {
        withValuesOf(event, db.sql("""
                INSERT INTO events (id, organizer_id, name, starts_at, venue, capacity, price_cents, status)
                VALUES (:id, :organizerId, :name, :startsAt, :venue, :capacity, :priceCents, :status)
                """).param("organizerId", event.organizerId()))
                .update();
    }

    @Override
    public Optional<Event> find(UUID id) {
        return db.sql(SELECT + "WHERE id = :id").param("id", id).query(JdbcEvents::toEvent).optional();
    }

    @Override
    public Optional<Event> findForUpdate(UUID id) {
        return db.sql(SELECT + "WHERE id = :id FOR UPDATE").param("id", id).query(JdbcEvents::toEvent).optional();
    }

    @Override
    public void update(Event event) {
        withValuesOf(event, db.sql("""
                UPDATE events
                SET name = :name, starts_at = :startsAt, venue = :venue, capacity = :capacity,
                    price_cents = :priceCents, status = :status
                WHERE id = :id
                """))
                .update();
    }

    @Override
    public List<Event> ownedBy(UUID organizerId) {
        return db.sql(SELECT + "WHERE organizer_id = :organizerId ORDER BY starts_at, id")
                .param("organizerId", organizerId)
                .query(JdbcEvents::toEvent)
                .list();
    }

    @Override
    public List<Event> published() {
        return db.sql(SELECT + "WHERE status = :status ORDER BY starts_at, id")
                .param("status", EventStatus.PUBLISHED.name())
                .query(JdbcEvents::toEvent)
                .list();
    }

    private static JdbcClient.StatementSpec withValuesOf(Event event, JdbcClient.StatementSpec statement) {
        EventDetails details = event.details();
        return statement
                .param("id", event.id())
                .param("name", details.name())
                .param("startsAt", details.startsAt().atOffset(ZoneOffset.UTC))
                .param("venue", details.venue())
                .param("capacity", details.capacity())
                .param("priceCents", details.priceCents())
                .param("status", event.status().name());
    }

    private static Event toEvent(ResultSet row, int index) throws SQLException {
        return new Event(
                row.getObject("id", UUID.class),
                row.getObject("organizer_id", UUID.class),
                new EventDetails(
                        row.getString("name"),
                        row.getObject("starts_at", OffsetDateTime.class).toInstant(),
                        row.getString("venue"),
                        row.getInt("capacity"),
                        row.getLong("price_cents")),
                EventStatus.valueOf(row.getString("status")));
    }
}

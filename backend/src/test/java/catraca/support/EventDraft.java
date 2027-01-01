package catraca.support;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import tools.jackson.databind.json.JsonMapper;

/** Request body of an event. Starts valid and with a name no other event has; each test changes what it needs. */
public final class EventDraft {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    private final Map<String, Object> fields = new LinkedHashMap<>();

    public EventDraft() {
        with("name", "Evento " + UUID.randomUUID());
        with("startsAt", inDays(30));
        with("venue", "Bar da Esquina");
        with("capacity", 10);
        with("priceCents", 10000);
    }

    /** 20:00 of that day in São Paulo, the way the API receives it. */
    public static String inDays(int days) {
        return LocalDate.now(SAO_PAULO).plusDays(days) + "T20:00";
    }

    public EventDraft with(String field, Object value) {
        fields.put(field, value);
        return this;
    }

    public EventDraft without(String field) {
        fields.remove(field);
        return this;
    }

    public String name() {
        return (String) fields.get("name");
    }

    public String json() {
        return MAPPER.writeValueAsString(fields);
    }
}

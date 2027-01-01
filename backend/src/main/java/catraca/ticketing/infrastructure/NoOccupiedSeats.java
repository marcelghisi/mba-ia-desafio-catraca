package catraca.ticketing.infrastructure;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import catraca.ticketing.domain.OccupiedSeats;

/** There are no tickets yet, so no seat is taken. To be replaced by the one that counts them. */
@Component
class NoOccupiedSeats implements OccupiedSeats {

    @Override
    public int countFor(UUID eventId) {
        return 0;
    }

    @Override
    public Map<UUID, Integer> countForAll(Collection<UUID> eventIds) {
        return eventIds.stream().collect(Collectors.toMap(Function.identity(), this::countFor));
    }
}

package catraca.ticketing.domain;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

import catraca.ticketing.domain.TicketGroups.Group;

/**
 * The numbers of an event, and the only place that says what each of them counts. The status always comes first: a
 * refunded ticket keeps its price and its check-in as a record, but is neither revenue nor an entry.
 */
public record Dashboard(long confirmed, long pending, long checkIns, int availableSeats, long revenueCents,
        long refunded) {

    /** @param groups all the tickets of the event, read at the same moment as the event itself */
    public static Dashboard of(Event event, List<Group> groups) {
        Predicate<Group> confirmed = in(TicketStatus.CONFIRMED);
        long occupied = sum(groups, group -> group.status().occupiesSeat(), Group::tickets);
        return new Dashboard(
                sum(groups, confirmed, Group::tickets),
                sum(groups, in(TicketStatus.PENDING), Group::tickets),
                sum(groups, confirmed.and(Group::checkedIn), Group::tickets),
                event.availableSeats(Math.toIntExact(occupied)),
                sum(groups, confirmed, Group::paidCents),
                sum(groups, in(TicketStatus.REFUNDED), Group::tickets));
    }

    private static Predicate<Group> in(TicketStatus status) {
        return group -> group.status() == status;
    }

    private static long sum(List<Group> groups, Predicate<Group> counted, ToLongFunction<Group> value) {
        return groups.stream().filter(counted).mapToLong(value).sum();
    }
}

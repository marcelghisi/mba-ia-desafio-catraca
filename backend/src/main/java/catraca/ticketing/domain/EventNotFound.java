package catraca.ticketing.domain;

/** The event does not exist or belongs to someone else; whoever asks must not be able to tell which. */
public class EventNotFound extends RuntimeException {
}

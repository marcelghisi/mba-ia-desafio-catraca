package catraca.ticketing.domain;

/** The event does not exist or is not on sale; whoever asks must not be able to tell which. */
public class EventNotAvailable extends RuntimeException {
}

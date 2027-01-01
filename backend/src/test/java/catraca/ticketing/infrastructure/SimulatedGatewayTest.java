package catraca.ticketing.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;

import catraca.ticketing.domain.CardNumber;
import catraca.ticketing.domain.TicketStatus;

class SimulatedGatewayTest {

    private static final Instant NOW = Instant.parse("2027-01-01T14:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void answersFollowTheCardTable() {
        Map.of("0001", TicketStatus.CONFIRMED, "0002", TicketStatus.DECLINED, "0003", TicketStatus.CONFIRMED,
                "0004", TicketStatus.DECLINED, "0009", TicketStatus.DECLINED, "1000", TicketStatus.DECLINED)
                .forEach((lastFour, status) -> assertThat(
                        new SimulatedGateway(CLOCK, 1).charge(cardEndingIn(lastFour)).status())
                        .as(lastFour).isEqualTo(status));
    }

    @Test
    void delaysStayInsideTheBriefRange() {
        for (String fast : List.of("0001", "0002", "0009")) {
            assertDelays(fast, 1, Duration.ofSeconds(2), Duration.ofSeconds(4));
        }
        for (String slow : List.of("0003", "0004")) {
            assertDelays(slow, 1, Duration.ofSeconds(30), Duration.ofSeconds(38));
        }
    }

    @Test
    void speedupDividesTheDelay() {
        assertDelays("0001", 10, Duration.ofMillis(200), Duration.ofMillis(400));
        assertDelays("0003", 10, Duration.ofMillis(3_000), Duration.ofMillis(3_800));
        assertThatIllegalArgumentException().isThrownBy(() -> new SimulatedGateway(CLOCK, 0));
    }

    /** Reads the file alone, because the gates do set the variable. */
    @Test
    void speedupIsOneByDefault() throws IOException {
        MutablePropertySources file = new MutablePropertySources();
        new YamlPropertySourceLoader().load("application", new ClassPathResource("application.yaml"))
                .forEach(file::addLast);

        assertThat(new PropertySourcesPropertyResolver(file).getProperty("catraca.gateway.speedup")).isEqualTo("1");
    }

    private static void assertDelays(String lastFour, int speedup, Duration min, Duration max) {
        SimulatedGateway gateway = new SimulatedGateway(CLOCK, speedup);

        List<Duration> delays = Stream.generate(() -> gateway.charge(cardEndingIn(lastFour)).at())
                .limit(2_000).map(at -> Duration.between(NOW, at)).toList();

        assertThat(delays).as(lastFour).allMatch(delay -> delay.compareTo(min) >= 0 && delay.compareTo(max) <= 0);
        assertThat(delays).as("drawn, not fixed").hasSizeGreaterThan(1).doesNotContainSequence(min, min, min);
    }

    private static CardNumber cardEndingIn(String lastFour) {
        return CardNumber.of("400000000000" + lastFour);
    }
}

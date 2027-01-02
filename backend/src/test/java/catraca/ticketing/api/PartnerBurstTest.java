package catraca.ticketing.api;

import static catraca.support.Burst.allAtOnce;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import catraca.support.ApiClient;
import catraca.support.EventDraft;

/** Every round uses a new event, and all of its requests leave at the same time. */
class PartnerBurstTest extends EventApiTest {

    private static final int ROUNDS = 10;
    private static final int PURCHASES = 30;

    ApiClient partner;

    @BeforeEach
    void openPartner() {
        partner = ApiClient.partner(port, "parceiro1");
    }

    @Test
    void thirtySimultaneousPartnerPurchasesSellExactlyFive() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            String event = createPublished(new EventDraft().with("capacity", 5));

            List<HttpResponse<String>> responses = allAtOnce(
                    Collections.nCopies(PURCHASES, () -> partnerPurchase(partner, event, "0001")));

            assertThat(responses).filteredOn(response -> response.statusCode() == 202).hasSize(5);
            assertSoldOut(responses);
            assertThat(ticketsOf(event)).hasSize(5);
            waitForDashboard(event, 5, 0, 0, 0, 50000, 0);
        }
    }

    @Test
    void bothChannelsTogetherSellExactlyFive() throws Exception {
        ApiClient participant = newParticipant();
        Set<Integer> accepted = new HashSet<>();

        for (int round = 0; round < ROUNDS; round++) {
            String event = createPublished(new EventDraft().with("capacity", 5));
            List<Callable<HttpResponse<String>>> requests = new ArrayList<>();
            requests.addAll(Collections.nCopies(PURCHASES / 2, () -> purchase(participant, event, "0001")));
            requests.addAll(Collections.nCopies(PURCHASES / 2, () -> partnerPurchase(partner, event, "0001")));
            Collections.shuffle(requests);

            List<HttpResponse<String>> responses = allAtOnce(requests);

            assertThat(responses).filteredOn(response -> Set.of(201, 202).contains(response.statusCode())).hasSize(5)
                    .allSatisfy(sold -> accepted.add(sold.statusCode()));
            assertSoldOut(responses);
            assertThat(ticketsOf(event)).hasSize(5);
        }

        assertThat(accepted).as("without a sale in each channel there was no dispute").containsOnly(201, 202);
    }

    private static void assertSoldOut(List<HttpResponse<String>> responses) {
        assertThat(responses).filteredOn(response -> response.statusCode() == 409).hasSize(25)
                .allSatisfy(refused -> assertThat(refused.body()).isEqualTo("{\"error\":\"sold_out\"}"));
    }
}

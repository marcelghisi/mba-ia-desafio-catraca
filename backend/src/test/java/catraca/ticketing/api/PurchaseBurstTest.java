package catraca.ticketing.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import catraca.support.ApiClient;
import catraca.support.EventDraft;
import catraca.support.Json;

/** Every round uses a new event, and all of its requests leave at the same time. */
class PurchaseBurstTest extends EventApiTest {

    private static final int ROUNDS = 10;
    private static final int PURCHASES = 30;

    @Test
    void thirtySimultaneousPurchasesSellExactlyFive() throws Exception {
        ApiClient participant = newParticipant();
        Set<String> codes = new HashSet<>();

        for (int round = 0; round < ROUNDS; round++) {
            String event = createPublished(new EventDraft().with("capacity", 5));

            List<HttpResponse<String>> responses = allAtOnce(
                    Collections.nCopies(PURCHASES, () -> purchase(participant, event, "0001")));

            assertThat(responses).filteredOn(response -> response.statusCode() == 201).hasSize(5)
                    .allSatisfy(sold -> codes.add(Json.body(sold).get("code").asString()));
            assertThat(responses).filteredOn(response -> response.statusCode() == 409).hasSize(25)
                    .allSatisfy(refused -> assertThat(refused.body()).isEqualTo("{\"error\":\"sold_out\"}"));
            assertThat(ticketsOf(event)).hasSize(5);
        }

        assertThat(codes).hasSize(ROUNDS * 5);
    }

    @Test
    void capacityNeverFallsBelowSeatsUnderConcurrency() throws Exception {
        ApiClient participant = newParticipant();
        int sold = 0;
        int reduced = 0;

        for (int round = 0; round < ROUNDS; round++) {
            EventDraft draft = new EventDraft().with("capacity", 12);
            String event = createPublished(draft);
            List<Callable<HttpResponse<String>>> requests = new ArrayList<>(
                    Collections.nCopies(PURCHASES, () -> purchase(participant, event, "0001")));
            for (int capacity : List.of(10, 8, 6, 5, 4, 3)) {
                String json = draft.with("capacity", capacity).json();
                requests.add(() -> owner.putJson(pathOf(event), json));
            }
            Collections.shuffle(requests);

            List<HttpResponse<String>> responses = allAtOnce(requests);

            assertThat(responses).extracting(HttpResponse::statusCode)
                    .allMatch(Set.of(200, 201, 409, 422)::contains);
            // 0001 is always approved, so no seat is released between the purchase and this count.
            assertThat(ticketsOf(event).size()).isLessThanOrEqualTo((int) row(event).get("capacity"));
            sold += count(responses, 201);
            reduced += count(responses, 200);
        }

        assertThat(sold).isPositive();
        assertThat(reduced).as("without a reduction accepted there was no dispute").isPositive();
    }

    private static int count(List<HttpResponse<String>> responses, int status) {
        return (int) responses.stream().filter(response -> response.statusCode() == status).count();
    }

    private static List<HttpResponse<String>> allAtOnce(List<Callable<HttpResponse<String>>> requests)
            throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService threads = Executors.newFixedThreadPool(requests.size())) {
            List<Future<HttpResponse<String>>> sent = requests.stream().map(request -> threads.submit(() -> {
                start.await();
                return request.call();
            })).toList();
            start.countDown();
            List<HttpResponse<String>> responses = new ArrayList<>();
            for (Future<HttpResponse<String>> response : sent) {
                responses.add(response.get());
            }
            return responses;
        }
    }
}

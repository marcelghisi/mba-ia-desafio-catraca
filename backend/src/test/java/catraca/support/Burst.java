package catraca.support;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Requests that all leave at the same time, each in its own thread. */
public final class Burst {

    private Burst() {
    }

    /** @return the responses, in the order of the requests */
    public static List<HttpResponse<String>> allAtOnce(List<Callable<HttpResponse<String>>> requests)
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

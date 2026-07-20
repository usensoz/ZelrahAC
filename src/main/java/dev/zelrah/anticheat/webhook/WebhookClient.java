package dev.zelrah.anticheat.webhook;

import dev.zelrah.anticheat.check.Violation;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;

public final class WebhookClient implements AutoCloseable {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final Semaphore inFlight = new Semaphore(64);
    private volatile URI endpoint;

    public void endpoint(String url) {
        endpoint = url == null || url.isBlank() ? null : URI.create(url);
    }

    public CompletableFuture<Void> send(Violation violation) {
        URI target = endpoint;
        if (target == null) return CompletableFuture.completedFuture(null);
        if (!inFlight.tryAcquire()) return CompletableFuture.completedFuture(null);
        String json = "{\"username\":\"ZelrahAC\",\"content\":\"" + escape(violation.playerName()
                + " failed " + violation.check().key() + " VL " + violation.violationLevel()
                + " confidence " + violation.confidence() + "% risk " + violation.risk()) + "\"}";
        HttpRequest request = HttpRequest.newBuilder(target).timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding()).thenApply(ignored -> (Void) null)
                .whenComplete((ignored, failure) -> inFlight.release());
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    @Override public void close() { }
}

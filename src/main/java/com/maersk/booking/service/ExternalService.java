package com.maersk.booking.service;

import com.maersk.booking.model.AvailableSpaceResponse;
import com.maersk.booking.model.ContainerAvailabilityRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;

@Service
public class ExternalService {

    private final WebClient webClient;
    private final Retry retrySpec;

    private final String checkAvailabilityUrl;
    private final long maxRetries;
    private final long retryDelayMs;

    public ExternalService(
            WebClient.Builder webClientBuilder,
            @Value("${external.service.check-availability-url}") String checkAvailabilityUrl,
            @Value("${external.service.max-retries}") long maxRetries,
            @Value("${external.service.retry-delay-ms}") long retryDelayMs) {
        this.checkAvailabilityUrl = checkAvailabilityUrl;
        this.maxRetries = maxRetries;
        this.retryDelayMs = retryDelayMs;
        this.webClient = webClientBuilder.baseUrl(checkAvailabilityUrl).build();

        this.retrySpec = Retry.fixedDelay(this.maxRetries, Duration.ofMillis(this.retryDelayMs))
                .filter(throwable -> {
                    return true;
                })
                .doBeforeRetry(retrySignal -> System.out.println(
                        "Attempting retry #" + retrySignal.totalRetries() +
                                " after failure: " + retrySignal.failure().getMessage()
                ));
    }

    public Mono<AvailableSpaceResponse> checkAvailability(ContainerAvailabilityRequest request) {
        return webClient.post()
                .uri(uriBuilder -> uriBuilder.path("").build())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .onStatus(HttpStatusCode::is4xxClientError, clientResponse -> Mono.error(new RuntimeException("External Client Error" + clientResponse.statusCode())))
                .onStatus(HttpStatusCode::is5xxServerError, clientResponse -> Mono.error(new RuntimeException("External Server Error" + clientResponse.statusCode())))
                .bodyToMono(AvailableSpaceResponse.class)
                .retryWhen(retrySpec);
    }
}

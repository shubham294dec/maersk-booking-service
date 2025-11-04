package com.maersk.booking.service;

import com.maersk.booking.model.ContainerAvailabilityRequest;
import com.maersk.booking.model.ContainerType;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.test.StepVerifier;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ExternalServiceTest {

    public static MockWebServer mockWebServer;
    private ExternalService externalService;

    private final ContainerAvailabilityRequest testRequest = new ContainerAvailabilityRequest(
            20, ContainerType.DRY, "UKLON", "CNSHA", 5);

    @BeforeAll
    public static void setUp() throws IOException {
        mockWebServer = new MockWebServer();
        mockWebServer.start();
    }

    @AfterAll
    public static void tearDown() throws IOException {
        mockWebServer.shutdown();
    }

    @BeforeEach
    public void initialize() {
        String baseUrl = String.format("http://localhost:%s", mockWebServer.getPort());
        externalService = new ExternalService(WebClient.builder(), baseUrl, 3, 50);
    }

    @Test
    public void checkAvailability_success() {
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"availableSpace\": 6}"));

        StepVerifier.create(externalService.checkAvailability(testRequest))
                .expectNextMatches(response ->
                        response.availableSpace() != null && response.availableSpace() == 6)
                .verifyComplete();
    }

    @Test
    public void checkAvailability_shouldRetryOn5xxError_thenSucceed() throws InterruptedException {
        mockWebServer.enqueue(new MockResponse().setResponseCode(503));
        mockWebServer.enqueue(new MockResponse().setResponseCode(503));
        mockWebServer.enqueue(new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("{\"availableSpace\": 1}"));

        StepVerifier.create(externalService.checkAvailability(testRequest))
                .expectNextMatches(response -> response.availableSpace() == 1)
                .verifyComplete();
        assertEquals(3, mockWebServer.getRequestCount());
    }

    @Test
    public void checkAvailability_shouldFailAfterMaxRetries() throws InterruptedException {
        mockWebServer.enqueue(new MockResponse().setResponseCode(503));
        mockWebServer.enqueue(new MockResponse().setResponseCode(503));
        mockWebServer.enqueue(new MockResponse().setResponseCode(503));
        mockWebServer.enqueue(new MockResponse().setResponseCode(503));

        StepVerifier.create(externalService.checkAvailability(testRequest))
                .expectError()
                .verify();
        assertEquals(4, mockWebServer.getRequestCount());
    }

    @Test
    public void checkAvailability_shouldNotRetryOn4xxError_thenFail() throws InterruptedException {
        mockWebServer.enqueue(new MockResponse().setResponseCode(400));

        StepVerifier.create(externalService.checkAvailability(testRequest))
                .expectError(RuntimeException.class)
                .verify();
        assertEquals(1, mockWebServer.getRequestCount());
    }
}

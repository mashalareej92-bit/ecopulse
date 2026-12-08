package com.ecopulse.air;

import com.ecopulse.station.Station;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Parsing of a recorded response, and the HTTP call against a server on localhost (never the internet). */
class OpenMeteoAirSourceTest {

    private final ObjectMapper json = new ObjectMapper();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    private static String recorded() throws IOException {
        try (InputStream in = OpenMeteoAirSourceTest.class.getResourceAsStream("/openmeteo/air-quality-current.json")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private List<AirSample> parse(String body, List<Station> stations) throws IOException {
        return OpenMeteoAirSource.parse(json.readTree(body), stations);
    }

    private static String location(String current) {
        return "{\"current\":{" + current + "}}";
    }

    private static final String GOOD = "\"time\":\"2026-12-08T17:00\",\"pm2_5\":12.34,\"pm10\":20";

    // ---------- parsing ----------

    @Test
    void recordedResponse_oneSamplePerStationInRequestOrder() throws IOException {
        List<Station> stations = Stations.seeded();

        List<AirSample> samples = parse(recorded(), stations);

        assertEquals(5, samples.size());
        assertEquals(stations, samples.stream().map(AirSample::station).toList());
        AirSample lahore = samples.get(2);
        assertEquals(new BigDecimal("111.5"), lahore.pm25());
        assertEquals(new BigDecimal("116.6"), lahore.pm10());
        assertEquals(Instant.parse("2026-12-08T17:00:00Z"), lahore.observedAt());
        assertEquals("LIVE", lahore.source());
    }

    @Test
    void aSingleStation_comesBackAsAnObject_andIsRoundedToOneDecimal() throws IOException {
        List<AirSample> samples = parse(location(GOOD), Stations.seeded().subList(0, 1));

        assertEquals(new BigDecimal("12.3"), samples.get(0).pm25());
        assertEquals(new BigDecimal("20.0"), samples.get(0).pm10());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"time\":\"2026-12-08T17:00\",\"pm2_5\":null,\"pm10\":20",
            "\"time\":\"2026-12-08T17:00\",\"pm2_5\":12",
            "\"time\":\"2026-12-08T17:00\",\"pm2_5\":\"12\",\"pm10\":20",
            "\"time\":\"2026-12-08T17:00\",\"pm2_5\":-1,\"pm10\":20",
            "\"time\":\"2026-12-08T17:00\",\"pm2_5\":12,\"pm10\":1000.5",
            "\"pm2_5\":12,\"pm10\":20",
            "\"time\":\"yesterday\",\"pm2_5\":12,\"pm10\":20"})
    void aStationWithoutUsableValues_isLeftOut_theOthersKept(String broken) throws IOException {
        List<Station> two = Stations.seeded().subList(0, 2);

        List<AirSample> samples = parse("[" + location(broken) + "," + location(GOOD) + "]", two);

        assertEquals(List.of(two.get(1)), samples.stream().map(AirSample::station).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "{\"error\":true,\"reason\":\"bad\"}", "[{\"current\":{}}]"})
    void aBodyThatDoesNotMatchTheRequest_throws(String body) {
        assertThrows(IllegalStateException.class, () -> parse(body, Stations.seeded()));
    }

    // ---------- HTTP ----------

    private OpenMeteoAirSource sourceAnswering(int status, String body, Duration delay, AtomicReference<String> uri)
            throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            if (uri != null) {
                uri.set(exchange.getRequestURI().toString());
            }
            try {
                Thread.sleep(delay.toMillis());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        AirSettings settings = new AirSettings("live", Duration.ofMinutes(30),
                "http://127.0.0.1:" + server.getAddress().getPort());
        return new OpenMeteoAirSource(RestClient.builder(), settings);
    }

    @Test
    void fetch_sendsOneRequestForAllStations() throws IOException {
        AtomicReference<String> uri = new AtomicReference<>();
        OpenMeteoAirSource source = sourceAnswering(200, recorded(), Duration.ZERO, uri);

        assertEquals(5, source.fetch(Stations.seeded()).size());

        String sent = uri.get().replace("%2C", ",");
        assertTrue(sent.startsWith("/v1/air-quality?"), sent);
        assertTrue(sent.contains("latitude=33.684400,33.565100,31.520400,24.860700,34.015100"), sent);
        assertTrue(sent.contains("longitude=73.047900,73.016900,74.358700,67.001100,71.524900"), sent);
        assertTrue(sent.contains(
                "current=pm2_5,pm10,nitrogen_dioxide,ozone,carbon_monoxide,sulphur_dioxide,us_aqi"), sent);
        assertTrue(sent.contains("timezone=UTC"), sent);
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 500})
    void fetch_httpError_throws(int status) throws IOException {
        OpenMeteoAirSource source = sourceAnswering(status, "{}", Duration.ZERO, null);

        assertThrows(RuntimeException.class, () -> source.fetch(Stations.seeded()));
    }

    @Test
    void fetch_badJson_throws() throws IOException {
        OpenMeteoAirSource source = sourceAnswering(200, "[{\"current\":", Duration.ZERO, null);

        assertThrows(RuntimeException.class, () -> source.fetch(Stations.seeded()));
    }

    @Test
    void fetch_slowerThanTheReadTimeout_throws() throws IOException {
        OpenMeteoAirSource source = sourceAnswering(200, "[]", Duration.ofSeconds(7), null);

        assertThrows(org.springframework.web.client.RestClientException.class,
                () -> source.fetch(Stations.seeded()));
    }
}

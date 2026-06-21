package com.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.Instant;

class TrackingServiceTest {

    @Test
    void publicConstructorIsAutowiredSoSpringCanChooseBetweenConstructors() throws Exception {
        // TrackingService has two constructors (the String one for Spring, the
        // RestClient one for tests). Spring needs @Autowired on the intended one;
        // without it, context startup fails with "No default constructor found".
        assertTrue(TrackingService.class.getConstructor(String.class)
                .isAnnotationPresent(Autowired.class));
    }

    @Test
    void findRaceSessionRequestsByMeetingKeyAndReturnsSession() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.test/v1/");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(
                        "https://api.test/v1/sessions?meeting_key=1280&session_name=Race"))
                .andRespond(withSuccess("""
                        [{"session_key":11307,"session_name":"Race",
                          "date_start":"2026-06-14T13:00:00+00:00",
                          "date_end":"2026-06-14T15:00:00+00:00",
                          "meeting_key":1280}]
                        """, MediaType.APPLICATION_JSON));

        TrackingService service = new TrackingService(builder.build());

        Optional<Session> session = service.findRaceSession(1280);

        assertTrue(session.isPresent());
        assertEquals(11307L, session.get().sessionKey());
        server.verify();
    }

    @Test
    void findRaceSessionReturnsEmptyWhenNoSessions() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.test/v1/");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(
                        "https://api.test/v1/sessions?meeting_key=1280&session_name=Race"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        TrackingService service = new TrackingService(builder.build());

        assertTrue(service.findRaceSession(1280).isEmpty());
        server.verify();
    }

    @Test
    void fetchLocationsBuildsEncodedDateWindowAndSortsByDate() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.test/v1/");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.test/v1/location?session_key=11307"
                        + "&driver_number=1"
                        + "&date%3E2026-06-14T13:00:00"
                        + "&date%3C2026-06-14T13:01:00"))
                .andRespond(withSuccess("""
                        [{"x":2.0,"y":2.0,"z":0.0,"date":"2026-06-14T13:00:00.500+00:00",
                          "driver_number":1,"session_key":11307},
                         {"x":1.0,"y":1.0,"z":0.0,"date":"2026-06-14T13:00:00.100+00:00",
                          "driver_number":1,"session_key":11307}]
                        """, MediaType.APPLICATION_JSON));

        TrackingService service = new TrackingService(builder.build());

        java.util.List<LocationSample> samples = service.fetchLocations(
                11307L, 1,
                java.time.Instant.parse("2026-06-14T13:00:00Z"),
                java.time.Instant.parse("2026-06-14T13:01:00Z"));

        assertEquals(2, samples.size());
        // sorted ascending by date: the 0.100 sample comes first
        assertEquals(1.0, samples.get(0).x());
        assertEquals(2.0, samples.get(1).x());
        server.verify();
    }
}

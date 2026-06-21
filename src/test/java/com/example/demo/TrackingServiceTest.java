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

class TrackingServiceTest {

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
}

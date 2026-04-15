package com.xiaozhi.location;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

import com.xiaozhi.exception.BaseException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class ShopLocationServiceTest {

    RestTemplate http = new RestTemplate();
    MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();

    RestTemplateBuilder builder() {
        RestTemplateBuilder builder = org.mockito.Mockito.mock(
            RestTemplateBuilder.class,
            org.mockito.Mockito.RETURNS_SELF
        );
        org.mockito.Mockito.when(builder.build()).thenReturn(http);
        return builder;
    }

    ShopLocationService service = new ShopLocationService(builder(), "test-key", "118.5", "31.6");

    @Test
    void returnsProviderRidingDistanceInMeters() {
        server
            .expect(requestTo(containsString("/v5/direction/walking?")))
            .andExpect(queryParam("origin", "118.510000,31.610000"))
            .andExpect(queryParam("destination", "118.500000,31.600000"))
            .andRespond(
                withSuccess(
                    "{\"status\":\"1\",\"route\":{\"paths\":[{\"distance\":\"1234\"}]}}",
                    MediaType.APPLICATION_JSON
                )
            );
        assertEquals(1234d, service.walking(118.51, 31.61).get("distanceMeters"));
        server.verify();
    }

    @Test
    void refusesInvalidCoordinatesBeforeSending() {
        assertThrows(BaseException.class, () -> service.walking(Double.NaN, 31d));
        assertThrows(BaseException.class, () -> service.walking(181d, 31d));
        server.verify();
    }

    @Test
    void noRouteDoesNotFallBackToStraightLine() {
        server
            .expect(anything())
            .andRespond(
                withSuccess(
                    "{\"status\":\"1\",\"route\":{\"paths\":[]}}",
                    MediaType.APPLICATION_JSON
                )
            );
        assertTrue(
            assertThrows(BaseException.class, () -> service.walking(118d, 31d))
                .getMessage()
                .contains("暂无可用步行路线")
        );
    }

    @Test
    void providerFailureDoesNotExposeKey() {
        server
            .expect(anything())
            .andRespond(
                withSuccess("{\"status\":\"0\",\"info\":\"test-key\"}", MediaType.APPLICATION_JSON)
            );
        assertFalse(
            assertThrows(BaseException.class, () -> service.walking(118d, 31d))
                .getMessage()
                .contains("test-key")
        );
    }

    @Test
    void overseasLocationHasActionableMessage() {
        server
            .expect(anything())
            .andRespond(
                withSuccess("{\"status\":\"0\",\"infocode\":\"20011\"}", MediaType.APPLICATION_JSON)
            );
        assertTrue(
            assertThrows(BaseException.class, () -> service.walking(-122d, 37d))
                .getMessage()
                .contains("模拟定位")
        );
    }

    @Test
    void missingConfigurationIsExplicitAndKeyIsNotInPublicInfo() {
        ShopLocationService empty = new ShopLocationService(new RestTemplateBuilder(), "", "", "");
        assertEquals(false, empty.info().get("locationReady"));
        assertThrows(BaseException.class, () -> empty.walking(118d, 31d));
        assertFalse(service.info().toString().contains("test-key"));
    }
}

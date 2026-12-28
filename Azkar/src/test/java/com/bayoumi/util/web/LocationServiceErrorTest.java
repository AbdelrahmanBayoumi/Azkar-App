package com.bayoumi.util.web;

import kong.unirest.UnirestException;
import org.junit.Test;

import java.net.UnknownHostException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LocationServiceErrorTest {

    @Test
    public void isNetworkFailure_detectsUnirestAndIoAndMessage() {
        assertTrue(LocationService.isNetworkFailure(new Exception("wrapped", new UnirestException("timeout"))));
        assertTrue(LocationService.isNetworkFailure(new Exception("wrapped", new UnknownHostException("ip-api.com"))));
        assertTrue(LocationService.isNetworkFailure(new Exception("Network error or host unreachable")));
        assertFalse(LocationService.isNetworkFailure(new Exception((String) null)));
        assertFalse(LocationService.isNetworkFailure(new IllegalStateException("unexpected")));
    }

    @Test
    public void categorizeError_handlesNullMessagesSafely() {
        assertEquals("Unknown error while fetching city data.", LocationService.categorizeError(null));
        assertEquals("Unknown error while fetching city data.", LocationService.categorizeError(new Exception((String) null)));
        assertEquals("No internet connection or endpoint unreachable.",
                LocationService.categorizeError(new Exception("x", new UnirestException("down"))));
        assertEquals("Server returned unexpected response format.",
                LocationService.categorizeError(new Exception("Invalid JSON from server")));
    }
}

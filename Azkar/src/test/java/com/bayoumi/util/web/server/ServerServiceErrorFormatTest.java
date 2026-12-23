package com.bayoumi.util.web.server;

import kong.unirest.HttpResponse;
import kong.unirest.JsonNode;
import kong.unirest.UnirestParsingException;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ServerServiceErrorFormatTest {

    @SuppressWarnings("unchecked")
    private static HttpResponse<JsonNode> mockResponse(int status, String statusText, JsonNode body, UnirestParsingException parsingError) {
        return (HttpResponse<JsonNode>) Proxy.newProxyInstance(
                HttpResponse.class.getClassLoader(),
                new Class<?>[]{HttpResponse.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getStatus":
                            return status;
                        case "getStatusText":
                            return statusText;
                        case "getBody":
                            return body;
                        case "getParsingError":
                            return Optional.ofNullable(parsingError);
                        default:
                            return null;
                    }
                }
        );
    }

    @Test
    public void isTransientHttpStatus_classifiesExpectedCodes() {
        assertTrue(ServerService.isTransientHttpStatus(0));
        assertTrue(ServerService.isTransientHttpStatus(408));
        assertTrue(ServerService.isTransientHttpStatus(429));
        assertTrue(ServerService.isTransientHttpStatus(502));
        assertTrue(ServerService.isTransientHttpStatus(503));
        assertTrue(ServerService.isTransientHttpStatus(504));

        assertFalse(ServerService.isTransientHttpStatus(400));
        assertFalse(ServerService.isTransientHttpStatus(401));
        assertFalse(ServerService.isTransientHttpStatus(404));
        assertFalse(ServerService.isTransientHttpStatus(500));
    }

    @Test
    public void formatApiError_handlesNullAndHttpDetails() {
        assertEquals("no response", ServerService.formatApiError(null));

        HttpResponse<JsonNode> badGateway = mockResponse(502, "Bad Gateway", null, null);
        assertEquals("HTTP 502 Bad Gateway", ServerService.formatApiError(badGateway));

        HttpResponse<JsonNode> badRequest = mockResponse(400, "Bad Request", new JsonNode("{\"message\":\"invalid\"}"), null);
        assertEquals("HTTP 400 Bad Request | body={\"message\":\"invalid\"}", ServerService.formatApiError(badRequest));
    }

    @Test
    public void formatApiError_truncatesLongBody() {
        StringBuilder longValue = new StringBuilder();
        for (int i = 0; i < 400; i++) {
            longValue.append('a');
        }
        HttpResponse<JsonNode> res = mockResponse(400, "Bad Request", new JsonNode("{\"msg\":\"" + longValue + "\"}"), null);
        String formatted = ServerService.formatApiError(res);
        assertTrue(formatted.contains("..."));
        assertTrue(formatted.length() < 340);
    }

    @Test
    public void formatApiError_includesParsingErrorWhenBodyNull() {
        UnirestParsingException parseError = new UnirestParsingException("<html>error</html>", new RuntimeException("Invalid JSON"));
        HttpResponse<JsonNode> res = mockResponse(500, "Internal Server Error", null, parseError);
        assertEquals(
                "HTTP 500 Internal Server Error | parseError=" + parseError.getMessage(),
                ServerService.formatApiError(res)
        );
    }
}

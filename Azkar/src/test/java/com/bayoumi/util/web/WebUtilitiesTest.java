package com.bayoumi.util.web;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class WebUtilitiesTest {

    @Test
    public void extractLatestVersion_returnsTagOnValid200Array() {
        String body = "[{\"tag_name\":\"v1.3.0\"},{\"tag_name\":\"v1.2.9\"}]";
        assertEquals("v1.3.0", WebUtilities.extractLatestVersion(200, body));
    }

    @Test
    public void extractLatestVersion_returnsNullOnRateLimitOrNon200() {
        String rateLimitBody = "{\"message\":\"API rate limit exceeded\"}";
        assertNull(WebUtilities.extractLatestVersion(403, rateLimitBody));
        assertNull(WebUtilities.extractLatestVersion(429, rateLimitBody));
        assertNull(WebUtilities.extractLatestVersion(500, "Internal Server Error"));
    }

    @Test
    public void extractLatestVersion_returnsNullOnNonArrayHtmlOrEmpty() {
        assertNull(WebUtilities.extractLatestVersion(200, "<html><body>Portal</body></html>"));
        assertNull(WebUtilities.extractLatestVersion(200, "[]"));
        assertNull(WebUtilities.extractLatestVersion(200, null));
    }

    @Test
    public void extractLatestVersion_handlesUtf8BomAndWhitespace() {
        String body = "\uFEFF  \n [{\"tag_name\":\"v1.3.0\"}] ";
        assertEquals("v1.3.0", WebUtilities.extractLatestVersion(200, body));
    }

    @Test
    public void extractLatestVersion_returnsNullOnMalformedJson() {
        assertNull(WebUtilities.extractLatestVersion(200, "[{\"tag_name\":\"v1.3.0\""));
        assertNull(WebUtilities.extractLatestVersion(200, "[\"v1.3.0\"]"));
        assertNull(WebUtilities.extractLatestVersion(200, "[{\"tag_name\":}]"));
    }

    @Test
    public void extractLatestVersion_returnsNullWhenTagNameIsMissingOrNull() {
        assertNull(WebUtilities.extractLatestVersion(200, "[{\"name\":\"release\"}]"));
        assertNull(WebUtilities.extractLatestVersion(200, "[{\"tag_name\":null}]"));
    }
}

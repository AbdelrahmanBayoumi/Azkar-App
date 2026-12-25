package com.bayoumi.util.web;

import org.junit.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IpCheckerTest {

    @Test
    public void getIp_returnsPrimaryWhenValid() throws IOException {
        List<String> called = new ArrayList<>();
        String ip = IpChecker.getIp(
                Arrays.asList("https://primary", "https://fallback"),
                endpoint -> {
                    called.add(endpoint);
                    return "1.2.3.4\n";
                }
        );
        assertEquals("1.2.3.4", ip);
        assertEquals(Collections.singletonList("https://primary"), called);
    }

    @Test
    public void getIp_fallsBackOnErrorAndInvalidHtml() throws IOException {
        String ip = IpChecker.getIp(
                Arrays.asList("https://first", "https://second", "https://third"),
                endpoint -> {
                    if ("https://first".equals(endpoint)) {
                        throw new IOException("HTTP 403");
                    }
                    if ("https://second".equals(endpoint)) {
                        return "<html>Blocked</html>";
                    }
                    return "2001:db8::1";
                }
        );
        assertEquals("2001:db8::1", ip);
    }

    @Test(expected = IOException.class)
    public void getIp_throwsWhenAllProvidersFail() throws IOException {
        IpChecker.getIp(
                Collections.singletonList("https://only"),
                endpoint -> {
                    throw new IOException("timeout");
                }
        );
    }

    @Test
    public void isValidIp_validatesIpv4AndIpv6() {
        assertTrue(IpChecker.isValidIp("192.168.1.1"));
        assertTrue(IpChecker.isValidIp("  8.8.8.8 "));
        assertTrue(IpChecker.isValidIp("2001:db8::1"));
        assertTrue(IpChecker.isValidIp("::ffff:192.0.2.128"));
        assertFalse(IpChecker.isValidIp(null));
        assertFalse(IpChecker.isValidIp(""));
        assertFalse(IpChecker.isValidIp("999.999.999.999"));
        assertFalse(IpChecker.isValidIp("<html>error</html>"));
        assertFalse(IpChecker.isValidIp(":"));
        assertFalse(IpChecker.isValidIp("403:"));
        assertFalse(IpChecker.isValidIp("12:34"));
        assertFalse(IpChecker.isValidIp("dead:beef"));
        assertFalse(IpChecker.isValidIp("2001:db8::1::2"));
    }
}

package com.bayoumi.util.web;

import kong.unirest.UnirestException;
import kong.unirest.json.JSONException;
import org.apache.http.NoHttpResponseException;
import org.apache.http.conn.ConnectTimeoutException;
import org.junit.Test;

import javax.net.ssl.SSLHandshakeException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Locale;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NetworkErrorClassifierTest {

    @Test
    public void isExpectedNetworkError_detectsCommonNetworkAndTlsExceptions() {
        assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new UnknownHostException("azkar.onrender.com")));
        assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new ConnectException("Connection refused")));
        assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new SocketTimeoutException("Read timed out")));
        assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new SocketException("Connection reset")));
        assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new SSLHandshakeException("PKIX path building failed")));
        assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new NoHttpResponseException("failed to respond")));
        assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new ConnectTimeoutException("timed out")));
        assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new UnirestException(new SocketTimeoutException("timeout"))));
        assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new UnirestException("Connection reset")));
    }

    @Test
    public void isExpectedNetworkError_returnsFalseForApplicationBugsAndJsonErrors() {
        assertFalse(NetworkErrorClassifier.isExpectedNetworkError(null));
        assertFalse(NetworkErrorClassifier.isExpectedNetworkError(new NullPointerException("boom")));
        assertFalse(NetworkErrorClassifier.isExpectedNetworkError(new IllegalStateException("bad state")));
        assertFalse(NetworkErrorClassifier.isExpectedNetworkError(new UnirestException(new JSONException("Invalid JSON"))));
        assertFalse(NetworkErrorClassifier.isExpectedNetworkError(new UnirestException(new IllegalStateException("timed out"))));
    }

    @Test
    public void isExpectedNetworkError_matchesUppercaseUnderTurkishLocaleAndPlainIo() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("tr", "TR"));
            assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new UnirestException("CONNECTION TIMED OUT")));
            assertTrue(NetworkErrorClassifier.isExpectedNetworkError(new UnirestException(new IOException("Connection reset"))));
        } finally {
            Locale.setDefault(original);
        }
    }
}

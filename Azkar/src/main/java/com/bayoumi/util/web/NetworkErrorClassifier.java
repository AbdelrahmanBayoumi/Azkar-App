package com.bayoumi.util.web;

import kong.unirest.UnirestException;
import org.apache.http.NoHttpResponseException;
import org.apache.http.conn.ConnectTimeoutException;
import org.apache.http.conn.HttpHostConnectException;

import javax.net.ssl.SSLException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Locale;

/**
 * Classifies transient or client-environment network exceptions that should be
 * logged locally instead of reported as application errors to Sentry.
 */
public final class NetworkErrorClassifier {

    private NetworkErrorClassifier() {
    }

    public static boolean isExpectedNetworkError(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth < 20) {
            if (current instanceof UnknownHostException
                    || current instanceof ConnectException
                    || current instanceof SocketTimeoutException
                    || current instanceof SocketException
                    || current instanceof NoRouteToHostException
                    || current instanceof SSLException
                    || current instanceof NoHttpResponseException
                    || current instanceof ConnectTimeoutException
                    || current instanceof HttpHostConnectException) {
                return true;
            }
            Throwable next = current.getCause();
            if (((current instanceof UnirestException && next == null) || current.getClass() == IOException.class)
                    && isNetworkMessage(current.getMessage())) {
                return true;
            }
            if (next == current) {
                break;
            }
            current = next;
            depth++;
        }
        return false;
    }

    private static boolean isNetworkMessage(String message) {
        if (message == null) {
            return false;
        }
        String lower = message.toLowerCase(Locale.ROOT);
        return lower.contains("timed out")
                || lower.contains("connection reset")
                || lower.contains("connection refused")
                || lower.contains("failed to respond")
                || lower.contains("unknownhost")
                || lower.contains("network is unreachable")
                || lower.contains("sslhandshakeexception")
                || lower.contains("sslexception");
    }
}

package com.bayoumi.util.web;

import org.junit.Test;

import java.net.SocketTimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RetryTaskTest {

    @Test
    public void execute_succeedsAfterTransientException() {
        AtomicInteger attempts = new AtomicInteger();
        boolean result = RetryTask.builder(() -> {
            if (attempts.incrementAndGet() == 1) {
                throw new RuntimeException(new SocketTimeoutException("timeout"));
            }
            return true;
        }).maxRetries(2).initialBackoffMs(1).threadName("TestRetryRecover").execute();

        assertTrue(result);
        assertEquals(2, attempts.get());
    }

    @Test
    public void execute_returnsFalseWhenRetriesExhausted() {
        AtomicInteger attempts = new AtomicInteger();
        boolean result = RetryTask.builder(() -> {
            attempts.incrementAndGet();
            return false;
        }).maxRetries(2).initialBackoffMs(1).threadName("TestRetryExhausted").execute();

        assertFalse(result);
        assertEquals(2, attempts.get());
    }

    @Test
    public void shouldLogAsWarning_distinguishesNetworkAndUnexpectedErrors() {
        assertTrue(RetryTask.shouldLogAsWarning(new RuntimeException(new SocketTimeoutException("timeout"))));
        assertFalse(RetryTask.shouldLogAsWarning(null));
        assertFalse(RetryTask.shouldLogAsWarning(new IllegalStateException("bug")));
    }
}

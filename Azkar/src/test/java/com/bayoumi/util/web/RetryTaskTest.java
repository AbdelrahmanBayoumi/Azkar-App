package com.bayoumi.util.web;

import org.junit.Test;

import java.net.SocketTimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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

    @Test
    public void execute_clearsLastExceptionWhenLaterAttemptReturnsFalse() {
        AtomicInteger attempts = new AtomicInteger();
        AtomicReference<Throwable> exhaustedWith = new AtomicReference<>(new IllegalStateException("sentinel"));
        boolean result = RetryTask.builder(() -> {
            if (attempts.incrementAndGet() == 1) {
                throw new RuntimeException(new SocketTimeoutException("timeout"));
            }
            return false;
        }).maxRetries(2).initialBackoffMs(1).threadName("TestRetryClear").build().execute(exhaustedWith::set);

        assertFalse(result);
        assertEquals(2, attempts.get());
        assertNull(exhaustedWith.get());
        assertFalse(RetryTask.shouldLogAsWarning(exhaustedWith.get()));
    }

    @Test
    public void execute_withJitterAndTinyBackoff_doesNotThrow() {
        AtomicInteger attempts = new AtomicInteger();
        boolean result = RetryTask.builder(() -> attempts.incrementAndGet() == 2)
                .maxRetries(2)
                .initialBackoffMs(1)
                .enableJitter(true)
                .threadName("TestRetryTinyJitter")
                .execute();

        assertTrue(result);
        assertEquals(2, attempts.get());
    }
}

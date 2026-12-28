package com.bayoumi.util.validation;

import org.junit.Test;

import java.net.InetAddress;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SingleInstanceTest {

    @Test
    public void notifyReturnsTrueWhenInstanceIsListening() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket server = new ServerSocket(0, 1, loopback)) {
            Thread t = new Thread(() -> {
                try (Socket c = server.accept()) {
                    new Scanner(c.getInputStream()).next();
                    PrintWriter out = new PrintWriter(c.getOutputStream(), true);
                    out.println("AZKAR");
                } catch (Exception ignored) {
                }
            });
            t.start();
            assertTrue(SingleInstance.notifyRunningInstance(loopback, server.getLocalPort()));
            t.join();
        }
    }

    @Test
    public void notifyReturnsFalseWhenAnotherProgramHoldsThePort() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        try (ServerSocket server = new ServerSocket(0, 1, loopback)) {
            Thread t = new Thread(() -> {
                try (Socket c = server.accept()) {
                    new Scanner(c.getInputStream()).next();
                    PrintWriter out = new PrintWriter(c.getOutputStream(), true);
                    out.println("HTTP/1.1 400");
                } catch (Exception ignored) {
                }
            });
            t.start();
            assertFalse(SingleInstance.notifyRunningInstance(loopback, server.getLocalPort()));
            t.join();
        }
    }

    @Test
    public void notifyReturnsFalseWhenNothingIsListening() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        int port;
        try (ServerSocket server = new ServerSocket(0, 1, loopback)) {
            port = server.getLocalPort();
        }
        assertFalse(SingleInstance.notifyRunningInstance(loopback, port));
    }

    @Test(timeout = 10000)
    public void notifyReturnsFalseWhenServerStaysSilent() throws Exception {
        InetAddress loopback = InetAddress.getLoopbackAddress();
        CountDownLatch release = new CountDownLatch(1);
        try (ServerSocket server = new ServerSocket(0, 1, loopback)) {
            Thread t = new Thread(() -> {
                try (Socket c = server.accept()) {
                    release.await(); // hold the connection open without replying
                } catch (Exception ignored) {
                }
            });
            t.start();
            long start = System.nanoTime();
            assertFalse(SingleInstance.notifyRunningInstance(loopback, server.getLocalPort()));
            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            assertTrue("took " + elapsedMs + " ms", elapsedMs < 5000);
            release.countDown();
            t.join();
        }
    }
}

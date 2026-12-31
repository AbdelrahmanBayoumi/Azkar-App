package com.bayoumi.util.gui.notification;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NotificationWindowGuardTest {

    @Test
    public void isPlatformWindowUnavailable_detectsDirectPlatformWindowFailure() {
        RuntimeException ex = new RuntimeException("could not create platform window");
        assertTrue(Notification.isPlatformWindowUnavailable(ex));
    }

    @Test
    public void isPlatformWindowUnavailable_detectsNestedCause() {
        RuntimeException root = new RuntimeException("could not create platform window");
        Exception wrapped = new Exception("notification failed", root);
        assertTrue(Notification.isPlatformWindowUnavailable(wrapped));
    }

    @Test
    public void isPlatformWindowUnavailable_detectsClosedWindowState() {
        IllegalStateException ex = new IllegalStateException("The window has already been closed");
        assertTrue(Notification.isPlatformWindowUnavailable(ex));
    }

    @Test
    public void isPlatformWindowUnavailable_returnsFalseForNullAndUnrelatedErrors() {
        assertFalse(Notification.isPlatformWindowUnavailable(null));
        assertFalse(Notification.isPlatformWindowUnavailable(new RuntimeException("unexpected error")));
        assertFalse(Notification.isPlatformWindowUnavailable(new RuntimeException()));
    }
}

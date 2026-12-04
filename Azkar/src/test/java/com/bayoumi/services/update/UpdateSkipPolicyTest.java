package com.bayoumi.services.update;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class UpdateSkipPolicyTest {

    @Test
    public void emptySkippedVersion_doesNotHide() {
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("", "1.3.2"));
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("   ", "1.3.2"));
    }

    @Test
    public void sameVersion_isHidden() {
        assertTrue(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.3.1", "1.3.1"));
    }

    @Test
    public void offeredOlderThanSkipped_isHidden() {
        assertTrue(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.3.2", "1.3.1"));
    }

    @Test
    public void offeredNewerThanSkipped_isNotHidden() {
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.3.1", "1.3.2"));
    }

    @Test
    public void releaseNewerThanSkippedPreRelease_sameNumbers_isNotHidden() {
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.4.0-beta", "1.4.0"));
    }

    @Test
    public void preReleaseOfferedVsSkippedRelease_sameNumbers_isHidden() {
        assertTrue(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.4.0", "1.4.0-beta"));
    }

    @Test
    public void leadingV_isHandled() {
        assertTrue(UpdateSkipPolicy.shouldHideAutomaticPrompt("v1.3.1", "1.3.1"));
        assertTrue(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.3.1", "v1.3.1"));
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("v1.3.1", "v1.3.2"));
    }

    @Test
    public void invalidOrMissingVersions_doNotHideAndDoNotThrow() {
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt(null, "1.3.1"));
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.3.1", null));
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("abc", "1.3.1"));
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.3.1", "abc"));
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.x.0", "1.3.1"));
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt("1.3.1", "1.x.0"));
        assertFalse(UpdateSkipPolicy.shouldHideAutomaticPrompt(" ", " "));
    }

    @Test
    public void shouldClearSkippedVersion_blankOrNullSkipped_returnsFalse() {
        assertFalse(UpdateSkipPolicy.shouldClearSkippedVersion("", "1.3.2"));
        assertFalse(UpdateSkipPolicy.shouldClearSkippedVersion("   ", "1.3.2"));
        assertFalse(UpdateSkipPolicy.shouldClearSkippedVersion(null, "1.3.2"));
    }

    @Test
    public void shouldClearSkippedVersion_unparseableInput_returnsFalse() {
        assertFalse(UpdateSkipPolicy.shouldClearSkippedVersion("abc", "1.3.2"));
        assertFalse(UpdateSkipPolicy.shouldClearSkippedVersion("1.3.1", "abc"));
        assertFalse(UpdateSkipPolicy.shouldClearSkippedVersion("1.x.0", "1.3.2"));
    }

    @Test
    public void shouldClearSkippedVersion_equalOrOlderOffered_returnsFalse() {
        assertFalse(UpdateSkipPolicy.shouldClearSkippedVersion("1.3.1", "1.3.1"));
        assertFalse(UpdateSkipPolicy.shouldClearSkippedVersion("1.3.2", "1.3.1"));
    }

    @Test
    public void shouldClearSkippedVersion_offeredStrictlyNewer_returnsTrue() {
        assertTrue(UpdateSkipPolicy.shouldClearSkippedVersion("1.3.1", "1.3.2"));
    }

    @Test
    public void shouldClearSkippedVersion_usesNumericComparison() {
        assertTrue(UpdateSkipPolicy.shouldClearSkippedVersion("1.3.9", "1.3.10"));
        assertFalse(UpdateSkipPolicy.shouldClearSkippedVersion("1.3.10", "1.3.9"));
    }
}

package com.bayoumi.util;

import org.junit.Assert;
import org.junit.Test;

public class VersionComparatorTest {

    @Test
    public void isNewerVersion_detectsPatchMinorAndMajorBumps() {
        Assert.assertTrue(VersionComparator.isNewerVersion("1.3.1", "1.3.0"));
        Assert.assertTrue(VersionComparator.isNewerVersion("1.4.0", "1.3.9"));
        Assert.assertTrue(VersionComparator.isNewerVersion("2.0.0", "1.99.99"));
    }

    @Test
    public void isNewerVersion_comparesNumericSegmentsNotStrings() {
        Assert.assertTrue(VersionComparator.isNewerVersion("1.3.10", "1.3.2"));
        Assert.assertTrue(VersionComparator.isNewerVersion("1.10.0", "1.9.9"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.2", "1.3.10"));
    }

    @Test
    public void isNewerVersion_equalVersionsAndMissingSegmentsAreNotNewer() {
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.0", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.0.0", "1.3"));
        Assert.assertFalse(VersionComparator.isNewerVersion("v1.3.0", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.0", "v1.3.0"));
    }

    @Test
    public void isNewerVersion_releaseIsNewerThanPreRelease() {
        Assert.assertTrue(VersionComparator.isNewerVersion("1.3.0", "1.3.0-beta"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.0-beta", "1.3.0"));
    }

    @Test
    public void isNewerVersion_ordersPublishedBetaTagsLexicographically() {
        // The project has published 0.9.2-beta, so suffix ordering is part of the contract.
        Assert.assertTrue(VersionComparator.isNewerVersion("0.9.2-beta", "0.9.2-alpha"));
        Assert.assertFalse(VersionComparator.isNewerVersion("0.9.2-alpha", "0.9.2-beta"));
        Assert.assertTrue(VersionComparator.isNewerVersion("0.9.2", "0.9.2-beta"));
    }

    @Test
    public void isNewerVersion_malformedInputIsNeverNewer() {
        Assert.assertFalse(VersionComparator.isNewerVersion("nightly", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.0", "nightly"));
        Assert.assertFalse(VersionComparator.isNewerVersion("", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.0", ""));
        Assert.assertFalse(VersionComparator.isNewerVersion("1..3", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.0-", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.4.", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.4.0-", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.+4.0", "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.0", "1.+4.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion(null, "1.3.0"));
        Assert.assertFalse(VersionComparator.isNewerVersion("1.3.0", null));
        Assert.assertFalse(VersionComparator.isNewerVersion(null, null));
    }
}

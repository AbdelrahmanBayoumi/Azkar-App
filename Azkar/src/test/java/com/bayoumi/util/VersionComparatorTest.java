package com.bayoumi.util;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class VersionComparatorTest {

    @Test
    public void newerPatchVersion_returnsTrue() {
        assertTrue(VersionComparator.isNewerVersion("1.3.2", "1.3.1"));
    }

    @Test
    public void olderVersion_returnsFalse() {
        assertFalse(VersionComparator.isNewerVersion("1.3.0", "1.3.1"));
    }

    @Test
    public void sameVersion_returnsFalse() {
        assertFalse(VersionComparator.isNewerVersion("1.3.1", "1.3.1"));
    }

    @Test
    public void releaseIsNewerThanPreRelease_sameNumbers() {
        assertTrue(VersionComparator.isNewerVersion("1.4.0", "1.4.0-beta"));
        assertFalse(VersionComparator.isNewerVersion("1.4.0-beta", "1.4.0"));
    }

    @Test
    public void leadingV_isIgnored() {
        assertTrue(VersionComparator.isNewerVersion("v1.3.2", "1.3.1"));
        assertFalse(VersionComparator.isNewerVersion("v1.3.1", "v1.3.1"));
    }

    @Test(expected = NumberFormatException.class)
    public void nonNumericVersionPart_throwsNumberFormatException() {
        VersionComparator.isNewerVersion("1.x.0", "1.3.1");
    }
}

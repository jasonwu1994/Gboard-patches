package dev.jason.gboardpatches.extension.toprowswipe;

import static org.junit.Assert.*;

import android.os.Bundle;
import android.os.Parcel;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class QuickJsStorageTransferTest {
    @Test public void smallSnapshotsKeepExistingBundleFormat() {
        Bundle payload = new Bundle();
        QuickJsStorageTransfer.put(payload, "data", "{}");
        assertEquals("{}", payload.getString("data"));
        assertEquals("{}", QuickJsStorageTransfer.get(payload, "data"));
        assertNull(QuickJsStorageTransfer.get(payload, "missing"));
    }

    @Test public void interruptedOrMissingTransfersAreNeverReadAsEmptyStorage() {
        Bundle payload = new Bundle();
        QuickJsStorageTransfer.put(payload, "data", "x".repeat(131072));
        Thread.currentThread().interrupt();
        try {
            assertNull(QuickJsStorageTransfer.get(payload, "data"));
        } finally {
            Thread.interrupted();
        }
        payload.remove("data.source");
        assertNull(QuickJsStorageTransfer.get(payload, "data"));
    }

    @Test public void largeSnapshotsAndChangesRoundTripWithoutLargeParcels() {
        String before = "{\"k\":\"" + "A😀中".repeat(300_000) + "\"}";
        String after = "{\"k\":\"" + "Z😀文".repeat(270_000) + "\"}";
        Bundle payload = new Bundle();
        QuickJsStorageTransfer.put(payload, "before", before);
        QuickJsStorageTransfer.put(payload, "after", after);
        Parcel parcel = Parcel.obtain();
        try {
            parcel.writeBundle(payload);
            assertTrue("Parcel bytes: " + parcel.dataSize(), parcel.dataSize() < 65536);
            parcel.setDataPosition(0);
            Bundle restored = parcel.readBundle();
            assertTrue(before.equals(QuickJsStorageTransfer.get(restored, "before")));
            assertTrue(after.equals(QuickJsStorageTransfer.get(restored, "after")));
            assertTrue(before.equals(QuickJsStorageTransfer.get(restored, "before")));
        } finally {
            parcel.recycle();
        }
    }
}

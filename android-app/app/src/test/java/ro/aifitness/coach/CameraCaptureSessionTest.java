package ro.aifitness.coach;

import org.junit.Test;

import static org.junit.Assert.*;

public class CameraCaptureSessionTest {
    @Test public void replacementClearsFirstPhotoAndRejectsLateDelivery() {
        CameraCaptureSession first = CameraCaptureSession.begin("session-a");
        byte[] captured = {1, 2};
        assertTrue(CameraCaptureSession.deliver(first.id, captured));
        CameraCaptureSession second = CameraCaptureSession.begin("session-b");
        try {
            assertArrayEquals(new byte[2], captured);
            byte[] late = {3};
            assertFalse(CameraCaptureSession.deliver(first.id, late));
            assertArrayEquals(new byte[1], late);
            assertNull(second.take(first.id));
            byte[] ownPhoto = {4};
            assertTrue(CameraCaptureSession.deliver(second.id, ownPhoto));
            assertSame(ownPhoto, second.take(second.id));
            assertNull(second.take(second.id));
        } finally {
            second.close();
        }
    }

    @Test public void cancellationWipesAnUnclaimedPhoto() {
        CameraCaptureSession capture = CameraCaptureSession.begin("session");
        byte[] photo = {1, 2};
        assertTrue(CameraCaptureSession.deliver(capture.id, photo));
        capture.close();
        assertArrayEquals(new byte[2], photo);
        assertNull(capture.take(capture.id));
    }
}

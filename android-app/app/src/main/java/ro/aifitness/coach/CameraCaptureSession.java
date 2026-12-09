package ro.aifitness.coach;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.UUID;

/** One non-persistent handoff from the private camera activity to its caller. */
final class CameraCaptureSession {
    static final String EXTRA_ID = "camera.request.id";
    private static WeakReference<CameraCaptureSession> active = new WeakReference<>(null);
    final String id = UUID.randomUUID().toString();
    final String token;
    private byte[] image;

    private CameraCaptureSession(String token) {
        this.token = token;
    }

    static synchronized CameraCaptureSession begin(String token) {
        CameraCaptureSession previous = active.get();
        if (previous != null) previous.close();
        CameraCaptureSession session = new CameraCaptureSession(token);
        active = new WeakReference<>(session);
        return session;
    }

    static synchronized boolean deliver(String id, byte[] bytes) {
        CameraCaptureSession session = active.get();
        if (session != null && session.id.equals(id) && session.image == null) {
            session.image = bytes;
            return true;
        }
        Arrays.fill(bytes, (byte) 0);
        return false;
    }

    byte[] take(String returnedId) {
        synchronized (CameraCaptureSession.class) {
            if (active.get() != this || !id.equals(returnedId)) return null;
            byte[] result = image;
            image = null;
            active.clear();
            return result;
        }
    }

    void close() {
        synchronized (CameraCaptureSession.class) {
            if (active.get() == this) active.clear();
            if (image != null) Arrays.fill(image, (byte) 0);
            image = null;
        }
    }
}

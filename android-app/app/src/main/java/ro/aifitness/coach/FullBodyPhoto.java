package ro.aifitness.coach;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.RectF;
import androidx.camera.core.ImageProxy;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.pose.Pose;
import com.google.mlkit.vision.pose.PoseDetection;
import com.google.mlkit.vision.pose.PoseDetector;
import com.google.mlkit.vision.pose.PoseLandmark;
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;

final class FullBodyPhoto {
    private static final int[] LANDMARKS = {
        PoseLandmark.NOSE, PoseLandmark.LEFT_EYE, PoseLandmark.RIGHT_EYE,
        PoseLandmark.LEFT_SHOULDER, PoseLandmark.RIGHT_SHOULDER, PoseLandmark.LEFT_ELBOW,
        PoseLandmark.RIGHT_ELBOW, PoseLandmark.LEFT_WRIST, PoseLandmark.RIGHT_WRIST,
        PoseLandmark.LEFT_INDEX, PoseLandmark.RIGHT_INDEX,
        PoseLandmark.LEFT_HIP, PoseLandmark.RIGHT_HIP, PoseLandmark.LEFT_KNEE, PoseLandmark.RIGHT_KNEE,
        PoseLandmark.LEFT_ANKLE, PoseLandmark.RIGHT_ANKLE, PoseLandmark.LEFT_HEEL, PoseLandmark.RIGHT_HEEL,
        PoseLandmark.LEFT_FOOT_INDEX, PoseLandmark.RIGHT_FOOT_INDEX
    };

    private FullBodyPhoto() {}

    // Called on the camera activity's worker. Takes ownership of the ImageProxy.
    static byte[] checkedJpeg(ImageProxy image) throws Exception {
        Bitmap bitmap;
        try {
            bitmap = uprightCrop(image);
        } finally {
            image.close();
        }
        try {
            PoseDetectorOptions options = new PoseDetectorOptions.Builder()
                    .setDetectorMode(PoseDetectorOptions.SINGLE_IMAGE_MODE).build();
            try (PoseDetector detector = PoseDetection.getClient(options)) {
                Pose pose = Tasks.await(detector.process(InputImage.fromBitmap(bitmap, 0)));
                if (!fits(pose, bitmap.getWidth(), bitmap.getHeight())) return null;
                try (JpegBuffer out = new JpegBuffer()) {
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out))
                        throw new IllegalStateException("JPEG encoding failed");
                    return out.toByteArray();
                }
            }
        } finally {
            bitmap.recycle();
        }
    }

    private static Bitmap uprightCrop(ImageProxy image) {
        ByteBuffer data = image.getPlanes()[0].getBuffer();
        byte[] raw = new byte[data.remaining()];
        Bitmap decoded;
        try {
            data.get(raw);
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 1;
            while (Math.max(image.getWidth(), image.getHeight()) / options.inSampleSize > 2048)
                options.inSampleSize *= 2;
            decoded = BitmapFactory.decodeByteArray(raw, 0, raw.length, options);
        } finally {
            Arrays.fill(raw, (byte) 0);
        }
        if (decoded == null) throw new IllegalArgumentException("Invalid JPEG");
        Bitmap oriented = null;
        try {
            Rect crop = image.getCropRect();
            float sx = (float) decoded.getWidth() / image.getWidth();
            float sy = (float) decoded.getHeight() / image.getHeight();
            Matrix rotation = new Matrix();
            rotation.postRotate(image.getImageInfo().getRotationDegrees());
            int left = Math.round(sx * crop.left);
            int top = Math.round(sy * crop.top);
            oriented = Bitmap.createBitmap(decoded, left, top, Math.round(sx * crop.right) - left,
                    Math.round(sy * crop.bottom) - top, rotation, true);
            return oriented;
        } finally {
            if (decoded != oriented) decoded.recycle();
        }
    }

    private static boolean fits(Pose pose, int width, int height) {
        RectF frame = CameraActivity.frame(width, height);
        for (int type : LANDMARKS) {
            PoseLandmark point = pose.getPoseLandmark(type);
            if (point == null || !(point.getInFrameLikelihood() >= .65f)
                    || !frame.contains(point.getPosition().x, point.getPosition().y)) return false;
        }
        float eye = Math.min(pose.getPoseLandmark(PoseLandmark.LEFT_EYE).getPosition().y,
                pose.getPoseLandmark(PoseLandmark.RIGHT_EYE).getPosition().y);
        float foot = Math.max(pose.getPoseLandmark(PoseLandmark.LEFT_FOOT_INDEX).getPosition().y,
                pose.getPoseLandmark(PoseLandmark.RIGHT_FOOT_INDEX).getPosition().y);
        // The landmark set ends at the eyes. Reserve space above them for the top of the head.
        float span = foot - eye;
        return span >= frame.height() * .45f && eye - frame.top >= span * .07f
                && frame.bottom - foot >= span * .01f;
    }

    private static final class JpegBuffer extends ByteArrayOutputStream {
        @Override public void close() {
            Arrays.fill(buf, (byte) 0);
            reset();
        }
    }
}


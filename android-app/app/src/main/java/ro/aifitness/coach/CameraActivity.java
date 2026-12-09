package ro.aifitness.coach;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.view.CameraController;
import androidx.camera.view.LifecycleCameraController;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Checks the actual photograph locally before releasing it for authenticated analysis. */
public class CameraActivity extends AppCompatActivity {
    static final String EXTRA_PERMISSION_DENIED = "camera.permissionDenied";
    private static final String CONSENT_TEXT = "Fotografiile nu sunt colectate, sunt folosite doar pentru calculul procentului de grasime corporala si clasarea cat mai apropiata de realitate";
    private static final String INSTRUCTION = "Stai cu fața spre cameră, cu mâinile pe lângă corp. Lasă spațiu deasupra capului și sub ambele picioare.";
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private LifecycleCameraController camera;
    private MaterialButton shutter;
    private TextView instruction;
    private int generation;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        var permission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) consent();
            else {
                setResult(RESULT_CANCELED, new Intent().putExtra(EXTRA_PERMISSION_DENIED, true));
                finish();
            }
        });
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) consent();
        else if (state == null) permission.launch(Manifest.permission.CAMERA);
        else finish();
    }

    private void consent() {
        new AlertDialog.Builder(this).setTitle("Înainte de fotografie")
                .setMessage(CONSENT_TEXT + ".\n\nDupă verificarea încadrării pe telefon, fotografia ajunge la serverul aplicației și la instanța Ollama configurată, care poate fi la distanță. Aplicația și backendul procesează imaginea în memorie, fără să o salveze.")
                .setPositiveButton("Confirm", (d, w) -> startPreview())
                .setNegativeButton("Reject", (d, w) -> finish())
                .setOnCancelListener(d -> finish()).show();
    }

    private void startPreview() {
        LinearLayout page = ActivityUi.column(this);
        FrameLayout scene = new FrameLayout(this);
        PreviewView view = new PreviewView(this);
        view.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        view.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        scene.addView(view);
        scene.addView(new Guide(this));
        page.addView(scene, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout controls = ActivityUi.column(this);
        controls.setBackgroundColor(ActivityUi.SURFACE);
        int pad = ActivityUi.dp(this, 12);
        controls.setPadding(pad, pad, pad, pad);
        instruction = ActivityUi.text(this, INSTRUCTION, 14, false);
        instruction.setGravity(Gravity.CENTER);
        instruction.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        controls.addView(instruction);
        shutter = ActivityUi.button(this, controls, "Fă fotografia");
        shutter.setEnabled(false);
        shutter.setOnClickListener(v -> capture());
        page.addView(controls);
        ActivityUi.installPage(this, page);
        camera = new LifecycleCameraController(this);
        camera.setEnabledUseCases(CameraController.IMAGE_CAPTURE);
        var ready = camera.getInitializationFuture();
        ready.addListener(() -> {
            if (isFinishing() || isDestroyed()) return;
            try {
                ready.get();
                if (!camera.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA))
                    camera.setCameraSelector(CameraSelector.DEFAULT_FRONT_CAMERA);
                view.setController(camera);
                camera.bindToLifecycle(this);
                view.getPreviewStreamState().observe(this, stream -> {
                    if (stream == PreviewView.StreamState.STREAMING && !busy) shutter.setEnabled(true);
                });
            } catch (Exception e) {
                Toast.makeText(this, "Camera nu este disponibilă pe acest dispozitiv.", Toast.LENGTH_LONG).show();
                finish();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private boolean busy;

    private void capture() {
        busy = true;
        shutter.setEnabled(false);
        int request = generation;
        camera.takePicture(ContextCompat.getMainExecutor(this), new ImageCapture.OnImageCapturedCallback() {
            @Override public void onCaptureSuccess(ImageProxy image) {
                if (!current(request)) {
                    image.close();
                    return;
                }
                // Changing the footer's height can resize the preview and rebind CameraX.
                // Keep the viewport stable until the photographed frame has been copied.
                instruction.announceForAccessibility("Verificăm dacă întregul corp este în cadru.");
                worker.execute(() -> verify(image, request));
            }

            @Override public void onError(ImageCaptureException e) {
                retry(request, "Fotografia nu a reușit. Încearcă din nou.");
            }
        });
    }

    private void verify(ImageProxy image, int request) {
        try {
            byte[] jpeg = FullBodyPhoto.checkedJpeg(image);
            runOnUiThread(() -> {
                if (!current(request)) {
                    if (jpeg != null) Arrays.fill(jpeg, (byte) 0);
                    return;
                }
                if (jpeg == null) {
                    retry(request, "Refă fotografia. Capul, mâinile și ambele picioare trebuie să fie vizibile în contur.");
                    return;
                }
                String id = getIntent().getStringExtra(CameraCaptureSession.EXTRA_ID);
                if (CameraCaptureSession.deliver(id, jpeg))
                    setResult(RESULT_OK, new Intent().putExtra(CameraCaptureSession.EXTRA_ID, id));
                finish();
            });
        } catch (Exception e) {
            runOnUiThread(() -> retry(request, "Încadrarea nu a putut fi verificată. Refă fotografia."));
        }
    }

    private boolean current(int request) {
        return request == generation && !isFinishing() && !isDestroyed();
    }

    private void retry(int request, String message) {
        if (!current(request)) return;
        busy = false;
        instruction.setText(message);
        shutter.setEnabled(true);
    }

    @Override protected void onPause() {
        super.onPause();
        generation++;
        busy = false;
        if (shutter != null) {
            shutter.setEnabled(false);
            instruction.setText(INSTRUCTION);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (camera != null && shutter != null) shutter.setEnabled(true);
    }

    @Override protected void onDestroy() {
        if (camera != null) camera.unbind();
        worker.shutdown();
        super.onDestroy();
    }

    static RectF frame(float width, float height) {
        float frameHeight = Math.min(height * .93f, width * 1.65f);
        float frameWidth = Math.min(width * .86f, frameHeight * .74f);
        return new RectF((width - frameWidth) / 2, (height - frameHeight) / 2,
                (width + frameWidth) / 2, (height + frameHeight) / 2);
    }

    private static final class Guide extends View {
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

        Guide(Context context) {
            super(context);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setColor(ActivityUi.ACCENT);
            stroke.setStrokeWidth(2 * getResources().getDisplayMetrics().density);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            RectF bounds = frame(getWidth(), getHeight());
            canvas.drawRoundRect(bounds, 16, 16, stroke);
        }
    }
}


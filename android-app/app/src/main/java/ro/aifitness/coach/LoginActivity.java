package ro.aifitness.coach;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private TextInputEditText email, password;
    private TextView status;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        Uri data = getIntent().getData();
        if (data != null && "aifitness".equals(data.getScheme())) {
            String token = data.getQueryParameter("token");
            if (token != null) try { TokenStore.save(this, token); openHome(); return; } catch (Exception ignored) { }
        }
        try { if (TokenStore.read(this) != null) { openHome(); return; } } catch (Exception ignored) { }

        LinearLayout l = ActivityUi.root(this, "Bun venit", "Intră în cont pentru spațiul tău personal de fitness.");
        TextView intro = ActivityUi.text(this, "Recomandări pentru mișcare și alimentație, adaptate obiectivelor tale.", 15, false);
        intro.setTextColor(ActivityUi.MUTED);
        l.addView(intro);
        l.addView(ActivityUi.space(this, 20));
        email = ActivityUi.field(this, l, "Email", "nume@exemplu.ro", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS | InputType.TYPE_CLASS_TEXT);
        password = ActivityUi.field(this, l, "Parolă", "Introdu parola", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        status = ActivityUi.text(this, "", 14, false);
        status.setTextColor(ActivityUi.MUTED);
        l.addView(status);
        ActivityUi.button(this, l, "Autentificare").setOnClickListener(v -> login());
        ActivityUi.secondaryButton(this, l, "Creează cont nou").setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
        ActivityUi.secondaryButton(this, l, "Continuă cu Google").setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(ApiClient.BASE + "/oauth2/authorization/google"))));
    }

    private void login() {
        JSONObject body = new JSONObject();
        try { body.put("email", email.getText().toString().trim()); body.put("password", password.getText().toString()); }
        catch (Exception e) { return; }
        status.setText("Autentificare…");
        io.execute(() -> {
            try {
                JSONObject result = ApiClient.request(this, "/api/auth/login", "POST", body, false);
                TokenStore.save(this, result.getString("accessToken"));
                runOnUiThread(this::openHome);
            } catch (Exception e) { runOnUiThread(() -> status.setText(e.getMessage())); }
        });
    }

    private void openHome() {
        Intent i = new Intent(this, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    @Override protected void onDestroy() { super.onDestroy(); io.shutdownNow(); }
}

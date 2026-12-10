package ro.aifitness.coach;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.button.MaterialButton;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private TextInputEditText email, password;
    private TextView status;
    private MaterialButton loginButton;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        Uri data = getIntent().getData();
        String oauthCode = data != null && "aifitness".equals(data.getScheme())
                ? data.getQueryParameter("code") : null;

        LinearLayout l = ActivityUi.root(this, "Bun venit", "Intră în cont pentru spațiul tău personal de fitness.");
        TextView intro = ActivityUi.text(this, "Recomandări pentru mișcare și alimentație, adaptate obiectivelor tale.", 15, false);
        intro.setTextColor(ActivityUi.MUTED);
        l.addView(intro);
        l.addView(ActivityUi.space(this, 20));
        email = ActivityUi.field(this, l, "Email", "nume@exemplu.ro", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS | InputType.TYPE_CLASS_TEXT);
        password = ActivityUi.field(this, l, "Parolă", "Introdu parola", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        email.setId(R.id.auth_email);
        password.setId(R.id.auth_password);
        email.setAutofillHints("emailAddress");
        password.setAutofillHints("password");
        status = ActivityUi.text(this, "", 14, false);
        status.setTextColor(ActivityUi.MUTED);
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        l.addView(status);
        loginButton = ActivityUi.button(this, l, "Autentificare");
        loginButton.setOnClickListener(v -> login());
        ActivityUi.secondaryButton(this, l, "Creează cont nou").setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
        ActivityUi.secondaryButton(this, l, "Continuă cu Google").setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(ApiClient.BASE + "/oauth2/authorization/google"))));
        if (oauthCode != null && !oauthCode.isBlank()) exchangeOAuthCode(oauthCode);
        else try { if (TokenStore.read(this) != null) openHome(); } catch (Exception ignored) { }
    }

    private void exchangeOAuthCode(String code) {
        loginButton.setEnabled(false);
        status.setText("Se finalizează autentificarea Google…");
        io.execute(() -> {
            try {
                JSONObject body = new JSONObject().put("code", code);
                JSONObject result = ApiClient.request(this, "/api/auth/exchange", "POST", body, false);
                TokenStore.save(this, result.getString("accessToken"));
                runOnUiThread(this::openHome);
            } catch (Exception e) {
                runOnUiThread(() -> {
                    loginButton.setEnabled(true);
                    status.setText("Codul de autentificare Google a expirat sau nu a putut fi folosit. Reia autentificarea.");
                });
            }
        });
    }

    private void login() {
        String emailValue = email.getText() == null ? "" : email.getText().toString().trim();
        String passwordValue = password.getText() == null ? "" : password.getText().toString();
        if (emailValue.isEmpty() || passwordValue.isEmpty()) {
            status.setText("Introdu adresa de email și parola pentru a continua.");
            return;
        }
        JSONObject body = new JSONObject();
        try { body.put("email", emailValue); body.put("password", passwordValue); }
        catch (Exception e) { return; }
        loginButton.setEnabled(false);
        status.setText("Se verifică datele de conectare…");
        io.execute(() -> {
            try {
                JSONObject result = ApiClient.request(this, "/api/auth/login", "POST", body, false);
                TokenStore.save(this, result.getString("accessToken"));
                runOnUiThread(this::openHome);
            } catch (Exception e) { runOnUiThread(() -> {
                loginButton.setEnabled(true);
                status.setText(e.getMessage() == null ? "Autentificarea nu a reușit. Încearcă din nou." : e.getMessage());
            }); }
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

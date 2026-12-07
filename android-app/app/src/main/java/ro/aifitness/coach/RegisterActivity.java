package ro.aifitness.coach;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RegisterActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private TextInputEditText name, email, password;
    private TextView status;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = ActivityUi.root(this, "Creează cont", "Un cont păstrează profilul și planurile tale la un loc.");
        name = ActivityUi.field(this, l, "Nume afișat", "Prenumele tău", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        email = ActivityUi.field(this, l, "Email", "nume@exemplu.ro", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        password = ActivityUi.field(this, l, "Parolă", "Alege o parolă sigură", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        status = ActivityUi.text(this, "", 14, false);
        status.setTextColor(ActivityUi.MUTED);
        l.addView(status);
        ActivityUi.button(this, l, "Creează contul").setOnClickListener(v -> register());
        ActivityUi.secondaryButton(this, l, "Înapoi la autentificare").setOnClickListener(v -> finish());
    }

    private void register() {
        if (name.getText().toString().trim().isEmpty() || email.getText().toString().trim().isEmpty() || password.getText().toString().isEmpty()) {
            status.setText("Completează toate câmpurile pentru a continua.");
            return;
        }
        JSONObject body = new JSONObject();
        try {
            body.put("displayName", name.getText().toString().trim());
            body.put("email", email.getText().toString().trim());
            body.put("password", password.getText().toString());
        } catch (Exception e) { return; }
        status.setText("Creez contul…");
        io.execute(() -> {
            try {
                JSONObject result = ApiClient.request(this, "/api/auth/register", "POST", body, false);
                TokenStore.save(this, result.getString("accessToken"));
                runOnUiThread(() -> {
                    Intent i = new Intent(this, MainActivity.class);
                    i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                    finish();
                });
            } catch (Exception e) { runOnUiThread(() -> status.setText(e.getMessage())); }
        });
    }

    @Override protected void onDestroy() { super.onDestroy(); io.shutdownNow(); }
}

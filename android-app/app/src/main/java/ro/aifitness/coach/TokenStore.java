package ro.aifitness.coach;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

public final class TokenStore {
    private static final String KEY_ALIAS = "fitness.jwt.aes";
    private static final String PREFS_NAME = "secure_session";
    private static final String TOKEN_KEY = "token";

    private TokenStore() {}

    public static synchronized void save(Context context, String token) throws GeneralSecurityException {
        if (token == null || token.trim().isEmpty()) {
            throw new IllegalArgumentException("JWT-ul nu poate fi gol.");
        }

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey());
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));

        String stored = Base64.encodeToString(iv, Base64.NO_WRAP)
                + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP);
        preferences(context).edit().putString(TOKEN_KEY, stored).apply();
    }

    /**
     * Returns null when no session is stored. If stored ciphertext is corrupt or the
     * Android Keystore key is unavailable, the stale session is cleared and an
     * exception is raised so the caller can send the user back to login.
     */
    public static synchronized String read(Context context) throws GeneralSecurityException {
        String stored = preferences(context).getString(TOKEN_KEY, null);
        if (stored == null) {
            return null;
        }

        try {
            String[] parts = stored.split(":", 2);
            if (parts.length != 2) {
                throw new GeneralSecurityException("Formatul sesiunii locale nu este valid.");
            }
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] encrypted = Base64.decode(parts[1], Base64.NO_WRAP);
            if (iv.length == 0 || encrypted.length == 0) {
                throw new GeneralSecurityException("Sesiunea locală este goală.");
            }

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), new GCMParameterSpec(128, iv));
            String token = new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
            if (token.trim().isEmpty()) {
                throw new GeneralSecurityException("JWT-ul salvat este gol.");
            }
            return token;
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            clear(context);
            if (e instanceof GeneralSecurityException) {
                throw (GeneralSecurityException) e;
            }
            throw new GeneralSecurityException("Sesiunea locală nu a putut fi decriptată.", e);
        }
    }

    static synchronized void clearIfCurrent(Context context, String token) {
        try {
            if (token.equals(read(context))) clear(context);
        } catch (GeneralSecurityException ignored) {
            // read() has already cleared the corrupt session.
        }
    }

    public static synchronized void clear(Context context) {
        preferences(context).edit().remove(TOKEN_KEY).apply();
    }

    private static SecretKey getOrCreateSecretKey() throws GeneralSecurityException {
        try {
            KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
            keyStore.load(null);
            if (keyStore.containsAlias(KEY_ALIAS)) {
                return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
            }

            KeyGenerator generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build());
            return generator.generateKey();
        } catch (java.security.KeyStoreException
                 | java.security.NoSuchAlgorithmException
                 | java.security.UnrecoverableKeyException
                 | java.security.cert.CertificateException
                 | java.io.IOException
                 | java.security.InvalidAlgorithmParameterException e) {
            throw new GeneralSecurityException("Android Keystore nu este disponibil.", e);
        }
    }

    private static SharedPreferences preferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}

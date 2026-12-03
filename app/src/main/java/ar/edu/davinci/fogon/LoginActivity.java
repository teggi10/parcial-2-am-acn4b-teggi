package ar.edu.davinci.fogon;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;

public class LoginActivity extends AppCompatActivity {
    private static final int MIN_PASSWORD_LENGTH = 6;

    // The request outlives a rotation, so its state and the visible screen are kept here.
    private static boolean working = false;
    private static LoginActivity visible = null;

    public void signIn(View view) {
        authenticate(false);
    }

    public void signUp(View view) {
        authenticate(true);
    }

    private void authenticate(boolean createAccount) {
        if (working) return;
        EditText emailInput = findViewById(R.id.emailInput);
        EditText passwordInput = findViewById(R.id.passwordInput);
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError(R.string.login_error_email);
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            showError(R.string.login_error_password);
            return;
        }

        findViewById(R.id.loginError).setVisibility(View.GONE);
        working = true;
        updateWorking();

        FirebaseAuth auth = FirebaseAuth.getInstance();
        Task<AuthResult> task = createAccount
                ? auth.createUserWithEmailAndPassword(email, password)
                : auth.signInWithEmailAndPassword(email, password);
        // No activity is attached to the listener, so the result is not lost when the screen rotates.
        task.addOnCompleteListener(result -> onAuthResult(result, createAccount));
    }

    private static void onAuthResult(Task<AuthResult> result, boolean createAccount) {
        working = false;
        LoginActivity activity = visible;
        if (activity == null) return;
        activity.updateWorking();
        if (result.isSuccessful()) {
            activity.openMain();
            return;
        }
        Exception error = result.getException();
        // Never log the credentials: only the kind of failure.
        Log.e("login", "Authentication failed: " + (error == null ? "unknown" : error.getClass().getSimpleName()));
        activity.showError(messageFor(error, createAccount));
    }

    private static int messageFor(Exception error, boolean createAccount) {
        if (error instanceof FirebaseNetworkException) return R.string.login_error_network;
        if (error instanceof FirebaseAuthUserCollisionException) return R.string.login_error_email_in_use;
        if (error instanceof FirebaseAuthWeakPasswordException) return R.string.login_error_weak_password;
        if (error instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) error).getErrorCode();
            if ("ERROR_INVALID_EMAIL".equals(code)) return R.string.login_error_email;
            // Wrong password, unknown user or disabled account: the same message avoids revealing which one.
            if (!createAccount) return R.string.login_error_credentials;
        }
        return R.string.login_error_generic;
    }

    private void showError(int messageRes) {
        TextView error = findViewById(R.id.loginError);
        error.setText(messageRes);
        error.setVisibility(View.VISIBLE);
    }

    private void updateWorking() {
        findViewById(R.id.buttonSignIn).setEnabled(!working);
        findViewById(R.id.buttonSignUp).setEnabled(!working);
        findViewById(R.id.loginProgress).setVisibility(working ? View.VISIBLE : View.GONE);
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime()
            );
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            // The sign in finished while the screen was being recreated.
            working = false;
            openMain();
            return;
        }
        visible = this;
        updateWorking();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (visible == this) visible = null;
    }
}

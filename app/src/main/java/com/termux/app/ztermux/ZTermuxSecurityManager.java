package com.termux.app.ztermux;

import android.app.Activity;
import android.content.Context;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import java.util.regex.Pattern;

public final class ZTermuxSecurityManager {

    private static boolean sSessionUnlocked = false;

    private static final Pattern DANGER_PATTERN = Pattern.compile(
        "(?i)(rm\\s+-[a-z]*r[a-z]*f[a-z]*\\s+/(?:\\s|$|\\*|system|vendor|data|boot|sdcard))" +
        "|(dd\\s+.*of=/dev/block/)" +
        "|(mkfs\\.[a-z0-9]+\\s+/dev/)" +
        "|(:\\(\\)\\s*\\{\\s*:\\|:\\&\\s*\\};:)" +
        "|(fastboot\\s+erase\\s+)" +
        "|(wipefs\\s+)"
    );

    public static void applyPrivacyFlag(Activity activity) {
        if (ZTermuxPrefs.isPrivacyScreenEnabled(activity)) {
            activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }

    public static boolean isDangerousCommand(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        return DANGER_PATTERN.matcher(text).find();
    }

    public static boolean canAuthenticate(Context ctx) {
        int res = BiometricManager.from(ctx).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL
        );
        return res == BiometricManager.BIOMETRIC_SUCCESS;
    }

    public static void resetSessionLock() {
        sSessionUnlocked = false;
    }

    public static void enforceBiometricLockIfNeeded(FragmentActivity activity, Runnable onUnlocked) {
        if (!ZTermuxPrefs.isBiometricLockEnabled(activity) || sSessionUnlocked || !canAuthenticate(activity)) {
            if (onUnlocked != null) onUnlocked.run();
            return;
        }

        BiometricPrompt prompt = new BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                    sSessionUnlocked = true;
                    if (onUnlocked != null) onUnlocked.run();
                }

                @Override
                public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                    activity.finish();
                }
            }
        );

        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
            .setTitle("Z-Termux Security Lock")
            .setSubtitle("Authenticate to unlock terminal access")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build();

        prompt.authenticate(info);
    }
}

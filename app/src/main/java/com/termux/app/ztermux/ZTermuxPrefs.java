package com.termux.app.ztermux;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class ZTermuxPrefs {

    private static final String PREFS_NAME = "ztermux_pro_prefs";
    private static final String KEY_THEME_ID = "theme_id";
    private static final String KEY_BIOMETRIC_LOCK = "biometric_lock";
    private static final String KEY_PRIVACY_SCREEN = "privacy_screen";
    private static final String KEY_DANGER_GUARD = "danger_guard";
    private static final String KEY_MINI_HUD = "mini_hud";
    private static final String KEY_QUICK_BAR = "quick_bar_visible";
    private static final String KEY_SNIPPETS = "custom_snippets_v1";

    public static final class Snippet {
        public final String title;
        public final String command;

        public Snippet(String title, String command) {
            this.title = title;
            this.command = command;
        }
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getThemeId(Context ctx) {
        return prefs(ctx).getString(KEY_THEME_ID, "titanium_black");
    }

    public static void setThemeId(Context ctx, String themeId) {
        prefs(ctx).edit().putString(KEY_THEME_ID, themeId).apply();
    }

    public static boolean isBiometricLockEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_BIOMETRIC_LOCK, false);
    }

    public static void setBiometricLockEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_BIOMETRIC_LOCK, enabled).apply();
    }

    public static boolean isPrivacyScreenEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_PRIVACY_SCREEN, false);
    }

    public static void setPrivacyScreenEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_PRIVACY_SCREEN, enabled).apply();
    }

    public static boolean isDangerGuardEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_DANGER_GUARD, true);
    }

    public static void setDangerGuardEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_DANGER_GUARD, enabled).apply();
    }

    public static boolean isMiniHudEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_MINI_HUD, true);
    }

    public static void setMiniHudEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_MINI_HUD, enabled).apply();
    }

    public static boolean isQuickBarVisible(Context ctx) {
        return prefs(ctx).getBoolean(KEY_QUICK_BAR, true);
    }

    public static void setQuickBarVisible(Context ctx, boolean visible) {
        prefs(ctx).edit().putBoolean(KEY_QUICK_BAR, visible).apply();
    }

    public static List<Snippet> getSnippets(Context ctx) {
        String raw = prefs(ctx).getString(KEY_SNIPPETS, null);
        List<Snippet> list = new ArrayList<>();
        if (raw == null) {
            list.add(new Snippet("Update Packages (pkg up)", "pkg update -y && pkg upgrade -y"));
            list.add(new Snippet("Root Shell (su)", "su"));
            list.add(new Snippet("Restart SystemUI (Root)", "su -c 'pkill -f com.android.systemui'"));
            list.add(new Snippet("Check Root & Kernel", "su -c 'uname -a && id && getenforce'"));
            list.add(new Snippet("Git Status & Quick Push", "git status -s && git add -A && git commit -m 'update' && git push"));
            list.add(new Snippet("Check Display DPI", "su -c 'wm size && wm density'"));
            list.add(new Snippet("Storage Permission Setup", "termux-setup-storage"));
            return list;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new Snippet(o.optString("title", "Command"), o.optString("command", "")));
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static void saveSnippets(Context ctx, List<Snippet> snippets) {
        try {
            JSONArray arr = new JSONArray();
            for (Snippet s : snippets) {
                JSONObject o = new JSONObject();
                o.put("title", s.title);
                o.put("command", s.command);
                arr.put(o);
            }
            prefs(ctx).edit().putString(KEY_SNIPPETS, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }
}

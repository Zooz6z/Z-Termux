package com.termux.app.ztermux;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ZTermuxUiController {

    private final TermuxActivity mActivity;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private LinearLayout mTabsContainer;
    private TextView mHudText;
    private TextView mRootBadge;
    private View mQuickBarContainer;
    private boolean mRootModeActive = false;

    private final Runnable mHudUpdater = new Runnable() {
        @Override
        public void run() {
            updateMiniHud();
            refreshSessionTabs();
            mHandler.postDelayed(this, 3000);
        }
    };

    public ZTermuxUiController(TermuxActivity activity) {
        this.mActivity = activity;
    }

    public void attach() {
        ZTermuxThemeManager.ensureDefaultThemeOnFirstRun(mActivity);
        ZTermuxSecurityManager.applyPrivacyFlag(mActivity);

        mTabsContainer = mActivity.findViewById(R.id.ztermux_session_tabs_container);
        mHudText = mActivity.findViewById(R.id.ztermux_mini_hud);
        mRootBadge = mActivity.findViewById(R.id.ztermux_root_badge);
        mQuickBarContainer = mActivity.findViewById(R.id.ztermux_quick_bar_container);

        bindHeaderButtons();
        bindQuickBarButtons();
        applyVisibilityStates();
        refreshSessionTabs();
        updateMiniHud();
    }

    public void onResume() {
        ZTermuxSecurityManager.applyPrivacyFlag(mActivity);
        ZTermuxSecurityManager.enforceBiometricLockIfNeeded(mActivity, null);
        mHandler.removeCallbacks(mHudUpdater);
        mHandler.post(mHudUpdater);
    }

    public void onPause() {
        mHandler.removeCallbacks(mHudUpdater);
    }

    private void bindHeaderButtons() {
        View menuDot = mActivity.findViewById(R.id.ztermux_dot_menu);
        if (menuDot != null) {
            menuDot.setOnClickListener(v -> {
                if (mActivity.getDrawer() != null) {
                    mActivity.getDrawer().openDrawer(Gravity.START);
                }
            });
        }

        View themeDot = mActivity.findViewById(R.id.ztermux_dot_theme);
        if (themeDot != null) {
            themeDot.setOnClickListener(v -> showThemePickerDialog());
        }

        View newTabBtn = mActivity.findViewById(R.id.ztermux_btn_new_tab);
        if (newTabBtn != null) {
            newTabBtn.setOnClickListener(v -> {
                if (mActivity.getTermuxTerminalSessionClient() != null) {
                    mActivity.getTermuxTerminalSessionClient().addNewSession(false, null);
                    mHandler.postDelayed(this::refreshSessionTabs, 250);
                }
            });
        }

        if (mRootBadge != null) {
            mRootBadge.setOnClickListener(v -> toggleRootShell());
        }

        View securityBtn = mActivity.findViewById(R.id.ztermux_btn_security);
        if (securityBtn != null) {
            securityBtn.setOnClickListener(v -> showSecuritySheet());
        }
    }

    private void bindQuickBarButtons() {
        setClick(R.id.ztermux_btn_paste, this::quickPaste);
        setClick(R.id.ztermux_btn_copy, this::quickCopy);
        setClick(R.id.ztermux_btn_copy_last, this::copyLastOutput);
        setClick(R.id.ztermux_btn_themes, this::showThemePickerDialog);
        setClick(R.id.ztermux_btn_snippets, this::showSnippetsDialog);
        setClick(R.id.ztermux_btn_search, this::showSearchDialog);
        setClick(R.id.ztermux_btn_export, this::exportLog);
        setClick(R.id.ztermux_btn_ctrl_c, () -> sendRawToSession("\u0003"));
        setClick(R.id.ztermux_btn_clear, () -> sendCommandToSession("clear"));
    }

    private void setClick(int id, Runnable action) {
        View v = mActivity.findViewById(id);
        if (v != null) v.setOnClickListener(view -> action.run());
    }

    private void applyVisibilityStates() {
        if (mHudText != null) {
            mHudText.setVisibility(ZTermuxPrefs.isMiniHudEnabled(mActivity) ? View.VISIBLE : View.GONE);
        }
        if (mQuickBarContainer != null) {
            mQuickBarContainer.setVisibility(ZTermuxPrefs.isQuickBarVisible(mActivity) ? View.VISIBLE : View.GONE);
        }
    }

    private void updateMiniHud() {
        if (mHudText == null || !ZTermuxPrefs.isMiniHudEnabled(mActivity)) return;
        try {
            ActivityManager am = (ActivityManager) mActivity.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            int ramPct = 0;
            if (am != null) {
                am.getMemoryInfo(mi);
                if (mi.totalMem > 0) {
                    ramPct = (int) (((mi.totalMem - mi.availMem) * 100L) / mi.totalMem);
                }
            }
            Intent batIntent = mActivity.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int batPct = -1;
            if (batIntent != null) {
                int level = batIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = batIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (level >= 0 && scale > 0) batPct = (level * 100) / scale;
            }
            String text = batPct >= 0
                ? String.format(Locale.US, "RAM %d%% · %d%%", ramPct, batPct)
                : String.format(Locale.US, "RAM %d%%", ramPct);
            mHudText.setText(text);
        } catch (Exception ignored) {
        }
    }

    public void refreshSessionTabs() {
        if (mTabsContainer == null) return;
        TermuxService service = mActivity.getTermuxService();
        if (service == null) return;
        List<TermuxSession> sessions = service.getTermuxSessions();
        TerminalSession current = mActivity.getCurrentSession();

        mTabsContainer.removeAllViews();
        float density = mActivity.getResources().getDisplayMetrics().density;
        int padH = (int) (10 * density);
        int padV = (int) (4 * density);
        int marginEnd = (int) (6 * density);

        for (int i = 0; i < sessions.size(); i++) {
            TerminalSession s = sessions.get(i).getTerminalSession();
            boolean isCurrent = (s == current);
            String title = s.getTitle();
            if (TextUtils.isEmpty(title)) {
                title = "#" + (i + 1);
            } else if (title.length() > 14) {
                title = title.substring(0, 14) + "…";
            }

            TextView tab = new TextView(mActivity);
            tab.setText(title);
            tab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            tab.setTypeface(Typeface.MONOSPACE, isCurrent ? Typeface.BOLD : Typeface.NORMAL);
            tab.setTextColor(isCurrent ? Color.parseColor("#30D158") : Color.parseColor("#B8B8C2"));
            tab.setPadding(padH, padV, padH, padV);
            tab.setBackgroundResource(isCurrent ? R.drawable.ztermux_glass_pill_active_bg : R.drawable.ztermux_glass_pill_bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd(marginEnd);
            tab.setLayoutParams(lp);
            tab.setOnClickListener(v -> {
                if (mActivity.getTermuxTerminalSessionClient() != null) {
                    mActivity.getTermuxTerminalSessionClient().setCurrentSession(s);
                    refreshSessionTabs();
                }
            });
            mTabsContainer.addView(tab);
        }
    }

    private void toggleRootShell() {
        mRootModeActive = !mRootModeActive;
        if (mRootModeActive) {
            sendCommandToSession("su");
            if (mRootBadge != null) {
                mRootBadge.setText("ROOT");
                mRootBadge.setTextColor(Color.parseColor("#30D158"));
                mRootBadge.setBackgroundResource(R.drawable.ztermux_glass_pill_active_bg);
            }
            toast("Switched to Root (su)");
        } else {
            sendCommandToSession("exit");
            if (mRootBadge != null) {
                mRootBadge.setText("SU");
                mRootBadge.setTextColor(Color.parseColor("#E5E5EA"));
                mRootBadge.setBackgroundResource(R.drawable.ztermux_glass_pill_bg);
            }
            toast("Exited Root shell");
        }
    }

    private void quickPaste() {
        ClipboardManager cm = (ClipboardManager) mActivity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) {
            toast("Clipboard is empty");
            return;
        }
        CharSequence clip = cm.getPrimaryClip().getItemAt(0).coerceToText(mActivity);
        if (TextUtils.isEmpty(clip)) {
            toast("Clipboard is empty");
            return;
        }
        String text = clip.toString();
        if (ZTermuxPrefs.isDangerGuardEnabled(mActivity) && ZTermuxSecurityManager.isDangerousCommand(text)) {
            new AlertDialog.Builder(mActivity)
                .setTitle("Danger Command Guard")
                .setMessage("Potentially destructive command detected:\n\n" + text + "\n\nPaste anyway?")
                .setPositiveButton("Paste", (d, w) -> sendRawToSession(text))
                .setNegativeButton("Cancel", null)
                .show();
        } else {
            sendRawToSession(text);
        }
    }

    private void quickCopy() {
        String selected = mActivity.getTerminalView() != null ? mActivity.getTerminalView().getStoredSelectedText() : null;
        if (!TextUtils.isEmpty(selected)) {
            copyToClipboard("Z-Termux Selection", selected);
            toast("Copied selection (" + selected.length() + " chars)");
            return;
        }
        String full = ZTermuxTranscriptHelper.getFullTranscript(mActivity.getCurrentSession());
        if (TextUtils.isEmpty(full)) {
            toast("Nothing to copy");
            return;
        }
        copyToClipboard("Z-Termux Output", full);
        toast("Copied full output (" + full.length() + " chars)");
    }

    private void copyLastOutput() {
        String last = ZTermuxTranscriptHelper.extractLastCommandOutput(mActivity.getCurrentSession());
        if (TextUtils.isEmpty(last)) {
            toast("No recent output found");
            return;
        }
        copyToClipboard("Z-Termux Last Output", last);
        int lines = last.split("\\r?\\n").length;
        toast("Copied last output (" + lines + " lines)");
    }

    private void showThemePickerDialog() {
        List<ZTermuxThemeManager.TerminalTheme> themes = ZTermuxThemeManager.THEMES;
        String[] labels = new String[themes.size()];
        String activeId = ZTermuxPrefs.getThemeId(mActivity);
        int checked = 0;
        for (int i = 0; i < themes.size(); i++) {
            labels[i] = themes.get(i).displayName;
            if (themes.get(i).id.equals(activeId)) checked = i;
        }

        new AlertDialog.Builder(mActivity)
            .setTitle("Z-Termux Color Themes")
            .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                ZTermuxThemeManager.TerminalTheme chosen = themes.get(which);
                ZTermuxThemeManager.applyTheme(mActivity, chosen);
                if (mActivity.getTermuxTerminalSessionClient() != null) {
                    mActivity.getTermuxTerminalSessionClient().checkForFontAndColors();
                }
                toast("Applied: " + chosen.displayName);
                dialog.dismiss();
            })
            .setNegativeButton("Close", null)
            .show();
    }

    private void showSnippetsDialog() {
        List<ZTermuxPrefs.Snippet> snippets = ZTermuxPrefs.getSnippets(mActivity);
        String[] items = new String[snippets.size()];
        for (int i = 0; i < snippets.size(); i++) {
            items[i] = snippets.get(i).title + "\n  $ " + snippets.get(i).command;
        }

        new AlertDialog.Builder(mActivity)
            .setTitle("Command Snippets")
            .setItems(items, (d, which) -> {
                String cmd = snippets.get(which).command;
                if (ZTermuxPrefs.isDangerGuardEnabled(mActivity) && ZTermuxSecurityManager.isDangerousCommand(cmd)) {
                    new AlertDialog.Builder(mActivity)
                        .setTitle("Danger Command Guard")
                        .setMessage("Run potentially dangerous command?\n\n" + cmd)
                        .setPositiveButton("Run", (d2, w2) -> sendCommandToSession(cmd))
                        .setNegativeButton("Cancel", null)
                        .show();
                } else {
                    sendCommandToSession(cmd);
                }
            })
            .setPositiveButton("+ Add", (d, w) -> showAddSnippetDialog())
            .setNegativeButton("Close", null)
            .show();
    }

    private void showAddSnippetDialog() {
        LinearLayout box = new LinearLayout(mActivity);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (18 * mActivity.getResources().getDisplayMetrics().density);
        box.setPadding(p, p / 2, p, 0);

        EditText titleEt = new EditText(mActivity);
        titleEt.setHint("Title (e.g. Push Z-SU)");
        titleEt.setInputType(InputType.TYPE_CLASS_TEXT);

        EditText cmdEt = new EditText(mActivity);
        cmdEt.setHint("Command (e.g. cd ~/Z-SU && git push)");
        cmdEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        box.addView(titleEt);
        box.addView(cmdEt);

        new AlertDialog.Builder(mActivity)
            .setTitle("New Command Snippet")
            .setView(box)
            .setPositiveButton("Save", (d, w) -> {
                String t = titleEt.getText().toString().trim();
                String c = cmdEt.getText().toString().trim();
                if (!t.isEmpty() && !c.isEmpty()) {
                    List<ZTermuxPrefs.Snippet> list = new ArrayList<>(ZTermuxPrefs.getSnippets(mActivity));
                    list.add(0, new ZTermuxPrefs.Snippet(t, c));
                    ZTermuxPrefs.saveSnippets(mActivity, list);
                    toast("Snippet saved");
                }
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void showSearchDialog() {
        EditText input = new EditText(mActivity);
        input.setHint("Search terminal output...");
        input.setInputType(InputType.TYPE_CLASS_TEXT);

        new AlertDialog.Builder(mActivity)
            .setTitle("Search Terminal")
            .setView(input)
            .setPositiveButton("Search", (d, w) -> {
                String q = input.getText().toString().trim();
                List<String> matches = ZTermuxTranscriptHelper.searchLines(mActivity.getCurrentSession(), q);
                if (matches.isEmpty()) {
                    toast("No matches for: " + q);
                    return;
                }
                String[] arr = matches.toArray(new String[0]);
                new AlertDialog.Builder(mActivity)
                    .setTitle("Matches (" + matches.size() + ") — Tap to copy")
                    .setItems(arr, (d2, which) -> {
                        copyToClipboard("Z-Termux Match", arr[which]);
                        toast("Copied matching line");
                    })
                    .setNegativeButton("Close", null)
                    .show();
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private void exportLog() {
        try {
            File f = ZTermuxTranscriptHelper.exportTranscriptToDownloads(mActivity, mActivity.getCurrentSession());
            toast("Saved log: " + f.getName());
        } catch (Exception e) {
            toast("Export failed: " + e.getMessage());
        }
    }

    private void showSecuritySheet() {
        final String[] options = new String[]{
            "Biometric App Lock (Fingerprint / PIN)",
            "Privacy Screen (Hide from Recents / Screenshots)",
            "Danger Command Guard (Block accidental rm -rf /)",
            "Show Mini Resource HUD (RAM & Battery)",
            "Show Quick Liquid Glass Action Bar"
        };
        final boolean[] states = new boolean[]{
            ZTermuxPrefs.isBiometricLockEnabled(mActivity),
            ZTermuxPrefs.isPrivacyScreenEnabled(mActivity),
            ZTermuxPrefs.isDangerGuardEnabled(mActivity),
            ZTermuxPrefs.isMiniHudEnabled(mActivity),
            ZTermuxPrefs.isQuickBarVisible(mActivity)
        };

        new AlertDialog.Builder(mActivity)
            .setTitle("Z-Termux Security & Controls")
            .setMultiChoiceItems(options, states, (dialog, which, isChecked) -> {
                switch (which) {
                    case 0:
                        ZTermuxPrefs.setBiometricLockEnabled(mActivity, isChecked);
                        break;
                    case 1:
                        ZTermuxPrefs.setPrivacyScreenEnabled(mActivity, isChecked);
                        ZTermuxSecurityManager.applyPrivacyFlag(mActivity);
                        break;
                    case 2:
                        ZTermuxPrefs.setDangerGuardEnabled(mActivity, isChecked);
                        break;
                    case 3:
                        ZTermuxPrefs.setMiniHudEnabled(mActivity, isChecked);
                        applyVisibilityStates();
                        break;
                    case 4:
                        ZTermuxPrefs.setQuickBarVisible(mActivity, isChecked);
                        applyVisibilityStates();
                        break;
                }
            })
            .setPositiveButton("Done", null)
            .show();
    }

    private void sendCommandToSession(String cmd) {
        sendRawToSession(cmd + "\n");
    }

    private void sendRawToSession(String text) {
        TerminalSession s = mActivity.getCurrentSession();
        if (s == null || text == null) return;
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        s.write(bytes, 0, bytes.length);
    }

    private void copyToClipboard(String label, String text) {
        ClipboardManager cm = (ClipboardManager) mActivity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
        }
    }

    private void toast(String msg) {
        Toast.makeText(mActivity, msg, Toast.LENGTH_SHORT).show();
    }
}

package com.termux.app.ztermux;

import android.content.Context;
import android.os.Environment;

import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalSession;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ZTermuxTranscriptHelper {

    private static final Pattern PROMPT_PATTERN = Pattern.compile(
        "^(?:.*[@:~\\]/\\w.-]+\\s*)?(?:\\$|#|❯|➜|»)\\s+.*$|^(?:~|/|\\w+@\\S+)\\s*(?:\\$|#|❯|➜)\\s*$"
    );

    public static String getFullTranscript(TerminalSession session) {
        if (session == null) return "";
        TerminalEmulator emulator = session.getEmulator();
        if (emulator == null || emulator.getScreen() == null) return "";
        String raw = emulator.getScreen().getTranscriptTextWithFullLinesJoined();
        return raw == null ? "" : raw.trim();
    }

    public static String extractLastCommandOutput(TerminalSession session) {
        String full = getFullTranscript(session);
        if (full.isEmpty()) return "";

        String[] rawLines = full.split("\\r?\\n");
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String l : rawLines) {
            lines.add(l);
        }

        int end = lines.size() - 1;
        while (end >= 0 && lines.get(end).trim().isEmpty()) {
            end--;
        }
        if (end < 0) return "";

        if (isPromptLine(lines.get(end))) {
            end--;
            while (end >= 0 && lines.get(end).trim().isEmpty()) {
                end--;
            }
        }
        if (end < 0) return full;

        int start = end;
        while (start >= 0 && !isPromptLine(lines.get(start))) {
            start--;
        }

        int contentStart = (start >= 0) ? start + 1 : Math.max(0, end - 30);
        if (contentStart > end) {
            return start >= 0 ? lines.get(start).trim() : lines.get(end).trim();
        }

        StringBuilder sb = new StringBuilder();
        for (int i = contentStart; i <= end; i++) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(lines.get(i));
        }
        return sb.toString().trim();
    }

    private static boolean isPromptLine(String line) {
        if (line == null) return false;
        String trimmed = line.trim();
        if (trimmed.isEmpty()) return false;
        return PROMPT_PATTERN.matcher(trimmed).matches();
    }

    public static List<String> searchLines(TerminalSession session, String query) {
        List<String> matches = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) return matches;
        String full = getFullTranscript(session);
        if (full.isEmpty()) return matches;

        String q = query.trim().toLowerCase(Locale.ROOT);
        String[] lines = full.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].toLowerCase(Locale.ROOT).contains(q)) {
                matches.add("L" + (i + 1) + ": " + lines[i].trim());
            }
        }
        return matches;
    }

    public static File exportTranscriptToDownloads(Context ctx, TerminalSession session) throws Exception {
        String full = getFullTranscript(session);
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (dir == null || (!dir.exists() && !dir.mkdirs())) {
            dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        }
        File outFile = new File(dir, "ZTermux_log_" + stamp + ".txt");
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            fos.write(full.getBytes(StandardCharsets.UTF_8));
            fos.flush();
        }
        return outFile;
    }
}

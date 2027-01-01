package com.termux.app.ztermux;

import android.content.Context;
import android.graphics.Color;

import com.termux.shared.termux.TermuxConstants;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

public final class ZTermuxThemeManager {

    public static final class TerminalTheme {
        public final String id;
        public final String displayName;
        public final int backgroundColor;
        public final int foregroundColor;
        public final int cursorColor;
        public final String propertiesContent;

        public TerminalTheme(String id, String displayName, String bgHex, String fgHex, String cursorHex, String palette) {
            this.id = id;
            this.displayName = displayName;
            this.backgroundColor = Color.parseColor(bgHex);
            this.foregroundColor = Color.parseColor(fgHex);
            this.cursorColor = Color.parseColor(cursorHex);
            this.propertiesContent =
                "background=" + bgHex + "\n" +
                "foreground=" + fgHex + "\n" +
                "cursor=" + cursorHex + "\n" +
                palette;
        }
    }

    public static final List<TerminalTheme> THEMES = Arrays.asList(
        new TerminalTheme(
            "titanium_black",
            "Apple Pro Titanium (Default)",
            "#050507", "#F2F2F7", "#30D158",
            "color0=#1C1C1E\ncolor1=#FF453A\ncolor2=#30D158\ncolor3=#FFD60A\n" +
            "color4=#64D2FF\ncolor5=#BF5AF2\ncolor6=#5AC8FA\ncolor7=#E5E5EA\n" +
            "color8=#636366\ncolor9=#FF6961\ncolor10=#4CD964\ncolor11=#FFE620\n" +
            "color12=#70D7FF\ncolor13=#DA8FFF\ncolor14=#70E1FF\ncolor15=#FFFFFF\n"
        ),
        new TerminalTheme(
            "oled_pure",
            "OLED Pure Black",
            "#000000", "#EAEAEF", "#FFFFFF",
            "color0=#141416\ncolor1=#FF3B30\ncolor2=#34C759\ncolor3=#FFCC00\n" +
            "color4=#0A84FF\ncolor5=#AF52DE\ncolor6=#5AC8FA\ncolor7=#D1D1D6\n" +
            "color8=#48484A\ncolor9=#FF6961\ncolor10=#30D158\ncolor11=#FFD60A\n" +
            "color12=#409CFF\ncolor13=#BF5AF2\ncolor14=#64D2FF\ncolor15=#FFFFFF\n"
        ),
        new TerminalTheme(
            "macos_dark",
            "macOS Terminal Pro",
            "#141519", "#F0F2F5", "#98C379",
            "color0=#1E2127\ncolor1=#E06C75\ncolor2=#98C379\ncolor3=#E5C07B\n" +
            "color4=#61AFEF\ncolor5=#C678DD\ncolor6=#56B6C2\ncolor7=#ABB2BF\n" +
            "color8=#5C6370\ncolor9=#E06C75\ncolor10=#98C379\ncolor11=#E5C07B\n" +
            "color12=#61AFEF\ncolor13=#C678DD\ncolor14=#56B6C2\ncolor15=#FFFFFF\n"
        ),
        new TerminalTheme(
            "emerald_matrix",
            "Emerald Hacker",
            "#040B07", "#D4FBE0", "#30D158",
            "color0=#0B1C12\ncolor1=#FF5C5C\ncolor2=#30D158\ncolor3=#E2F57A\n" +
            "color4=#38BDF8\ncolor5=#A78BFA\ncolor6=#2DD4BF\ncolor7=#C2F0D1\n" +
            "color8=#3E6B50\ncolor9=#FF7B7B\ncolor10=#4ADE80\ncolor11=#F0FF99\n" +
            "color12=#7DD3FC\ncolor13=#C4B5FD\ncolor14=#5EEAD4\ncolor15=#F0FFF4\n"
        ),
        new TerminalTheme(
            "tokyo_night",
            "Tokyo Night Storm",
            "#1A1B26", "#C0CAF5", "#7AA2F7",
            "color0=#15161E\ncolor1=#F7768E\ncolor2=#9ECE6A\ncolor3=#E0AF68\n" +
            "color4=#7AA2F7\ncolor5=#BB9AF7\ncolor6=#7DCFFF\ncolor7=#A9B1D6\n" +
            "color8=#414868\ncolor9=#F7768E\ncolor10=#9ECE6A\ncolor11=#E0AF68\n" +
            "color12=#7AA2F7\ncolor13=#BB9AF7\ncolor14=#7DCFFF\ncolor15=#C0CAF5\n"
        ),
        new TerminalTheme(
            "titanium_light",
            "Titanium Frosted Light",
            "#F5F5F7", "#1C1C1E", "#007AFF",
            "color0=#1C1C1E\ncolor1=#D70015\ncolor2=#248A3D\ncolor3=#B25000\n" +
            "color4=#0040DD\ncolor5=#8944AB\ncolor6=#0071A4\ncolor7=#E5E5EA\n" +
            "color8=#636366\ncolor9=#FF3B30\ncolor10=#34C759\ncolor11=#FF9500\n" +
            "color12=#007AFF\ncolor13=#AF52DE\ncolor14=#32ADE6\ncolor15=#000000\n"
        )
    );

    public static TerminalTheme getCurrentTheme(Context ctx) {
        String id = ZTermuxPrefs.getThemeId(ctx);
        for (TerminalTheme t : THEMES) {
            if (t.id.equals(id)) return t;
        }
        return THEMES.get(0);
    }

    public static boolean applyTheme(Context ctx, TerminalTheme theme) {
        ZTermuxPrefs.setThemeId(ctx, theme.id);
        try {
            File colorsFile = TermuxConstants.TERMUX_COLOR_PROPERTIES_FILE;
            File parent = colorsFile.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            try (FileOutputStream fos = new FileOutputStream(colorsFile, false)) {
                fos.write(theme.propertiesContent.getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static void ensureDefaultThemeOnFirstRun(Context ctx) {
        File colorsFile = TermuxConstants.TERMUX_COLOR_PROPERTIES_FILE;
        if (!colorsFile.exists() || colorsFile.length() == 0) {
            applyTheme(ctx, getCurrentTheme(ctx));
        }
    }
}

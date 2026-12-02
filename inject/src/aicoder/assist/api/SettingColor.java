package aicoder.assist.api;

import aicoder.assist.gfx.Color;

/** The value of a {@link ColorSetting}. */
public class SettingColor extends Color {
    public SettingColor() {
    }

    public SettingColor(int r, int g, int b) {
        super(r, g, b, 255);
    }

    public SettingColor(int r, int g, int b, int a) {
        super(r, g, b, a);
    }
}

package aicoder.assist.aurora;

import aicoder.assist.Client;
import aicoder.assist.gfx.Color;
import aicoder.assist.gfx.GuiRenderer;
import aicoder.assist.gfx.GuiTheme;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/**
 * Small notices in the bottom left corner of the game: a rectangle in the menu's own look that slides in
 * from the left edge, stays for a few seconds while a line along its bottom edge draws back, and slides
 * out again. New ones appear at the bottom and push the older ones up.
 */
public final class Toasts {
    private Toasts() {
    }

    public static final int POP = 0, DEATH = 1;

    /** One notice. {@link #detail} may be changed while it is showing (a death's cause can arrive after the death). */
    public static final class Toast {
        final int kind;
        final String name;
        public String tag, detail, number, after;
        final double seconds;
        double age, lift = -1;

        Toast(int kind, String name, double seconds) {
            this.kind = kind;
            this.name = name;
            this.seconds = seconds;
        }
    }

    private static final double IN = 0.32, OUT = 0.28;
    private static final Style S = new Style();
    private static final List<Toast> toasts = new ArrayList<>();
    private static long last;

    /**
     * Shows a notice. It reads: name, detail, number, after; the number is drawn in the accent color.
     * For "Steve pop 3 totem" that is "Steve", "pop", "3", "totem".
     */
    public static Toast push(int kind, String tag, String name, String detail, String number, String after, double seconds, int limit) {
        Toast toast = new Toast(kind, clean(name), seconds);
        toast.tag = tag;
        toast.detail = detail;
        toast.number = number;
        toast.after = after;
        toasts.add(toast);
        // Over the limit, the oldest that is not already leaving starts to leave now
        int showing = 0;
        for (Toast t : toasts) if (t.age < t.seconds - OUT) showing++;
        for (Toast t : toasts) {
            if (showing <= limit) break;
            if (t.age < t.seconds - OUT) {
                t.age = t.seconds - OUT;
                showing--;
            }
        }
        return toast;
    }

    public static void clear() {
        toasts.clear();
    }

    /** The bundled font has Latin letters only; anything else becomes a question mark instead of a blank. */
    public static String clean(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) i++; // an old-style color code
            else out.append(c >= 32 && c < 256 && c != 127 ? c : '?');
        }
        return out.toString();
    }

    /** {@code bottom} is how far above the bottom edge the lowest notice sits, in design pixels; {@code size} enlarges the notices themselves. */
    public static void render(GuiGraphics graphics, double bottom, double size) {
        long now = System.nanoTime();
        double delta = last == 0 ? 0 : Math.min(0.1, (now - last) / 1e9);
        last = now;
        if (toasts.isEmpty()) return;

        var window = Client.mc.getWindow();
        double width = window.getWidth(), height = window.getHeight();
        double guiScale = width / Math.max(1, window.getGuiScaledWidth());
        double base = Math.max(0.6, Math.min(1, Math.min(width / 1920, height / 1080))), u = base * size;
        GuiRenderer g = AuroraScreen.R;
        GuiTheme theme = g.theme;

        Fx.animate = Client.animations;
        g.begin(graphics, guiScale);
        Ui.palette(S, width, height);

        double margin = 18 * base, gap = 10 * u, h = Math.round(58 * u);
        double y = height - bottom * base - h;
        for (int i = toasts.size() - 1; i >= 0; i--) {
            Toast t = toasts.get(i);
            t.age += delta;
            if (t.age >= t.seconds) {
                toasts.remove(i);
                continue;
            }

            // Where it should be, and a quick glide there when the ones below it change
            if (t.lift < 0) t.lift = y;
            else t.lift += (y - t.lift) * Math.min(1, delta * 12);

            double w = width(theme, t, u);
            double in = ease(Math.min(1, t.age / IN)), out = ease(Math.min(1, (t.seconds - t.age) / OUT));
            double shown = Client.animations ? Math.min(in, out) : 1;
            double x = Math.round(margin - (w + margin + 40 * u) * (1 - shown));

            g.scissorStart(0, 0, width, height);
            draw(g, theme, t, x, Math.round(t.lift), w, h, u);
            g.scissorEnd();

            // The slot it takes up shrinks as it leaves, so the ones above settle down smoothly
            y -= (h + gap) * out;
        }
        g.end();
    }

    private static double ease(double t) {
        return 1 - Math.pow(1 - t, 3);
    }

    private static final double SIZE = 15, TAG = 10.5;

    private static double width(GuiTheme theme, Toast t, double u) {
        double text = Fx.textWidth(theme, t.name, SIZE, 0.3, u) + part(theme, t.detail, u) + part(theme, t.number, u) + part(theme, t.after, u);
        double tag = Fx.textWidth(theme, t.tag, TAG, 2.6, u);
        return Math.round(Math.max(250 * u, Math.min(560 * u, 52 * u + Math.max(text, tag) + 22 * u)));
    }

    private static double part(GuiTheme theme, String text, double u) {
        return text == null || text.isEmpty() ? 0 : 7 * u + Fx.textWidth(theme, text, SIZE, 0.3, u);
    }

    private static void draw(GuiRenderer g, GuiTheme theme, Toast t, double x, double y, double w, double h, double u) {
        Color accent = t.kind == DEATH ? S.pink : S.green, accent2 = t.kind == DEATH ? S.violet : S.teal;

        // Nothing is blurred behind it out here, so a dark sheet first keeps the text readable on any view
        Fx.box(g, x, y, w, h, 5 * u, Fx.rgba(4, 10, 24, 0.5));
        Ui.panel(g, x, y, w, h, u, 5 * u, false);

        // Mark at the left: a lit bar and a bead
        double bar = Math.max(2, Math.round(3 * u));
        g.quad(x + 9 * u, y + 13 * u, bar, h - 26 * u, accent, accent, accent2, accent2);
        Fx.glowRect(g, x + 9 * u, y + 13 * u, bar, h - 26 * u, 9 * u, Fx.a(accent, 0.22));
        double pulse = 0.85 + 0.15 * Math.sin(Math.PI * 2 * Fx.phase(2.4));
        double cx = x + 31 * u, cy = y + h / 2 - 1.5 * u;
        Fx.glowDot(g, cx, cy, 5 * u, 9 * u * pulse, accent, 1);
        Fx.circle(g, cx, cy, 5 * u, accent);
        Fx.circle(g, cx, cy, 2 * u, Fx.rgba(255, 255, 255, 0.9));

        // Tag above, the sentence below
        // On tinted glass the accent is close to the glass itself, so the words in it are lifted towards white
        Color ink = Ui.glass() ? Fx.mix(accent, Fx.rgba(255, 255, 255, 1), 0.62) : accent;
        Fx.TextBatch text = Fx.text(g, u);
        double tx = x + 50 * u, limit = x + w - 16 * u;
        text.put(t.tag, tx, y + 11 * u, TAG, ink, 2.6, Fx.BOLD);
        double ty = y + 27 * u;
        tx = word(text, theme, t.name, tx, ty, S.title, true, limit, u);
        tx = word(text, theme, t.detail, tx, ty, S.dim, false, limit, u);
        tx = word(text, theme, t.number, tx, ty, ink, true, limit, u);
        word(text, theme, t.after, tx, ty, S.dim, false, limit, u);

        // The line that draws back towards the left as the time runs out
        double left = Fx.clamp01(1 - t.age / Math.max(0.01, t.seconds - OUT));
        double lineH = Math.max(2, Math.round(2.5 * u)), inset = 6 * u, full = w - inset * 2, ly = y + h - lineH - 4 * u;
        g.quad(x + inset, ly, full, lineH, Fx.rgba(255, 255, 255, 0.10));
        if (left > 0) {
            g.quad(x + inset, ly, full * left, lineH, accent, Fx.mix(accent, accent2, left));
            Fx.glowRect(g, x + inset, ly, full * left, lineH, 6 * u, Fx.a(accent, 0.16));
        }
    }

    /** Puts one piece of the sentence, cut short with dots if it would run past {@code limit}. Returns where the next piece starts. */
    private static double word(Fx.TextBatch text, GuiTheme theme, String s, double x, double y, Color c, boolean bold, double limit, double u) {
        if (s == null || s.isEmpty() || x >= limit) return x;
        String shown = s;
        while (shown.length() > 1 && x + Fx.textWidth(theme, shown.equals(s) ? shown : shown + "...", SIZE, 0.3, u) > limit) shown = shown.substring(0, shown.length() - 1);
        if (!shown.equals(s)) shown = shown.stripTrailing() + "...";
        text.put(shown, x, y, SIZE, c, 0.3, bold ? Fx.BOLD : 0);
        return x + Fx.textWidth(theme, shown, SIZE, 0.3, u) + 7 * u;
    }
}

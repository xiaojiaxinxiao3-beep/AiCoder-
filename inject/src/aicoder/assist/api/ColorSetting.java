package aicoder.assist.api;

/**
 * A color. The menu has no color picker, so the color is kept as three whole-number settings (red, green,
 * blue), which are what the settings list shows and what the config file stores; the opacity stays at its
 * default. {@link SettingGroup#add} puts those three in the list in place of this setting.
 */
public class ColorSetting extends Setting<SettingColor> {
    final Setting<Integer>[] channels;
    private final SettingColor value = new SettingColor();

    @SuppressWarnings("unchecked")
    private ColorSetting(Builder b) {
        super(b);
        String[] names = {"red", "green", "blue"};
        int[] defaults = {b.defaultValue.r, b.defaultValue.g, b.defaultValue.b};
        channels = new Setting[3];
        for (int i = 0; i < 3; i++) {
            IntSetting.Builder channel = new IntSetting.Builder().name(name + "-" + names[i]).description(description).defaultValue(defaults[i]).range(0, 255);
            if (b.visible != null) channel.visible(b.visible);
            channels[i] = channel.build();
        }
    }

    @Override
    public SettingColor get() {
        value.set(channels[0].get(), channels[1].get(), channels[2].get(), defaultValue.a);
        return value;
    }

    @Override
    public void set(SettingColor color) {
        if (channels == null) return;
        channels[0].set(color.r);
        channels[1].set(color.g);
        channels[2].set(color.b);
    }

    @Override
    public void reset() {
        for (Setting<Integer> channel : channels) channel.reset();
    }

    @Override
    public void load(String text) {
    }

    public static class Builder extends Setting.Builder<Builder, SettingColor> {
        public Builder() {
            defaultValue = new SettingColor();
        }

        @Override
        public Setting<SettingColor> build() {
            return new ColorSetting(this);
        }
    }
}

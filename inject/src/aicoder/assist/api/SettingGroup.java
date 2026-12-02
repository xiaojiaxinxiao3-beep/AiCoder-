package aicoder.assist.api;

import java.util.ArrayList;
import java.util.List;

public class SettingGroup {
    public final String name;
    public final List<Setting<?>> settings = new ArrayList<>();

    SettingGroup(String name) {
        this.name = name;
    }

    public <T> Setting<T> add(Setting<T> setting) {
        // A color is shown and stored as its three channels
        if (setting instanceof ColorSetting) settings.addAll(java.util.Arrays.asList(((ColorSetting) setting).channels));
        else settings.add(setting);
        return setting;
    }
}

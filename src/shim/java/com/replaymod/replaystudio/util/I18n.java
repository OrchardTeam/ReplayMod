package com.replaymod.replaystudio.util;

import java.util.function.BiFunction;

public class I18n {
    private static BiFunction<String, Object[], String> i18n;

    public static void setI18n(BiFunction<String, Object[], String> i18n) {
        I18n.i18n = i18n;
    }

    public static String format(String key, Object... args) {
        return i18n.apply(key, args);
    }
}

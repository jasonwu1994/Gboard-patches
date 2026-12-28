package dev.jason.gboardpatches.extension.calculator;

import java.util.Locale;

import dev.jason.gboardpatches.calculator.BuildConfig;

/** Locale selection for calculator labels and announcements. */
final class GboardCalculatorText {
    private GboardCalculatorText() {
    }

    static String localized(String chinese, String english) {
        return "zh".equalsIgnoreCase(Locale.getDefault().getLanguage()) ? chinese : english;
    }

    static String dismiss() {
        Locale locale = Locale.getDefault();
        String language = locale.getLanguage();
        String tag = locale.toLanguageTag();
        if ("zh".equals(language)) {
            String country = locale.getCountry();
            boolean traditional = "Hant".equals(locale.getScript()) || (locale.getScript().isEmpty()
                    && ("TW".equals(country) || "HK".equals(country) || "MO".equals(country)));
            tag = traditional ? "zh-Hant" : "zh-Hans";
        }
        if ("in".equals(language)) language = "id";
        if ("pt".equals(language)) tag = "pt-BR";
        for (String[] label : BuildConfig.DISMISS_LABELS) {
            if (label[0].equals(tag) || label[0].equals(language)) return label[1];
        }
        return BuildConfig.DISMISS_DEFAULT;
    }
}

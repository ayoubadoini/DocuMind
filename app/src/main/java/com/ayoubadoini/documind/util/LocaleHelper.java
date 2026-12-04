package com.ayoubadoini.documind.util;

import android.content.Context;
import android.content.res.Configuration;

import java.util.Locale;

public final class LocaleHelper {
    /** Empeche l'instanciation du helper de locale. */
    private LocaleHelper() { }

    /** Cree un contexte dont les ressources suivent le code de langue fourni. */
    public static Context wrap(Context context, String language) {
        Locale locale = Locale.forLanguageTag(language);
        Locale.setDefault(locale);
        Configuration configuration = new Configuration(context.getResources().getConfiguration());
        configuration.setLocale(locale);
        configuration.setLayoutDirection(locale);
        return context.createConfigurationContext(configuration);
    }
}

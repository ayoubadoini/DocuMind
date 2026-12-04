package com.ayoubadoini.documind.util;

import android.content.Context;
import android.content.SharedPreferences;

public class PrefsManager {
    private final SharedPreferences preferences;

    /** Ouvre le magasin de preferences prive de DocuMind. */
    public PrefsManager(Context context) {
        preferences = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Retourne le code de langue de l'interface. */
    public String getLanguage() { return preferences.getString("language", "en"); }
    /** Enregistre la langue de l'interface. */
    public void setLanguage(String value) { preferences.edit().putString("language", value).apply(); }
    /** Retourne le hash sale du PIN ou une chaine vide. */
    public String getPinHash() { return preferences.getString("pin_hash", ""); }
    /** Enregistre le hash PBKDF2 du PIN. */
    public void setPinHash(String value) { preferences.edit().putString("pin_hash", value).apply(); }
    /** Retourne le nombre d'echecs PIN consecutifs. */
    public int getPinFailedAttempts() { return preferences.getInt("pin_failed_attempts", 0); }
    /** Enregistre le nombre d'echecs PIN consecutifs. */
    public void setPinFailedAttempts(int value) { preferences.edit().putInt("pin_failed_attempts", value).apply(); }
    /** Retourne l'heure de fin du blocage temporaire PIN. */
    public long getPinLockoutUntil() { return preferences.getLong("pin_lockout_until", 0L); }
    /** Enregistre l'heure de fin du blocage temporaire PIN. */
    public void setPinLockoutUntil(long value) { preferences.edit().putLong("pin_lockout_until", value).apply(); }
    /** Indique si l'authentification biometricale est activee. */
    public boolean isBiometricUnlockEnabled() { return preferences.getBoolean("biometric_unlock", false); }
    /** Enregistre le choix de deverrouillage biometrique. */
    public void setBiometricUnlockEnabled(boolean value) {
        preferences.edit().putBoolean("biometric_unlock", value).apply();
    }
    /** Indique si les captures d'ecran sont bloquees, actives par defaut. */
    public boolean isSecureScreenEnabled() { return preferences.getBoolean("secure_screen", true); }
    /** Enregistre le choix de protection des captures et de l'apercu recent. */
    public void setSecureScreenEnabled(boolean value) {
        preferences.edit().putBoolean("secure_screen", value).apply();
    }
    /** Indique si les rappels locaux ont ete explicitement actives. */
    public boolean isRemindersEnabled() { return preferences.getBoolean("reminders_enabled", false); }
    /** Enregistre le consentement aux notifications de rappel. */
    public void setRemindersEnabled(boolean value) {
        preferences.edit().putBoolean("reminders_enabled", value).apply();
    }
    /** Retourne le mode d'apparence enregistre. */
    public String getThemeMode() { return preferences.getString("theme_mode", "system"); }
    /** Enregistre le mode clair, sombre ou systeme. */
    public void setThemeMode(String value) { preferences.edit().putString("theme_mode", value).apply(); }
    /** Retourne la langue cible preferee. */
    public String getTargetLanguage() { return preferences.getString("target_language", "fr"); }
    /** Enregistre la langue cible preferee. */
    public void setTargetLanguage(String value) { preferences.edit().putString("target_language", value).apply(); }
    /** Retourne l'ordre de tri de la bibliotheque. */
    public String getSortOrder() { return preferences.getString("sort_order", "date"); }
    /** Enregistre l'ordre de tri de la bibliotheque. */
    public void setSortOrder(String value) { preferences.edit().putString("sort_order", value).apply(); }
    /** Indique si la sauvegarde optionnelle est activee. */
    public boolean isBackupEnabled() { return preferences.getBoolean("backup_enabled", false); }
    /** Enregistre le choix de sauvegarde optionnelle. */
    public void setBackupEnabled(boolean value) { preferences.edit().putBoolean("backup_enabled", value).apply(); }
    /** Indique si l'introduction a deja ete vue. */
    public boolean isOnboardingSeen() { return preferences.getBoolean("onboarding_seen", false); }
    /** Enregistre la fin de l'introduction. */
    public void setOnboardingSeen(boolean value) { preferences.edit().putBoolean("onboarding_seen", value).apply(); }
    /** Indique si l'utilisateur a choisi de continuer sans compte. */
    public boolean isLocalMode() { return preferences.getBoolean("local_mode", false); }
    /** Enregistre le choix de fonctionnement local. */
    public void setLocalMode(boolean value) { preferences.edit().putBoolean("local_mode", value).apply(); }
    /** Indique si l'avertissement de confidentialite Firestore a deja ete accepte. */
    public boolean hasAcceptedBackupWarning() {
        return preferences.getBoolean("backup_warning_seen", false);
    }
    /** Memorise l'acceptation de l'avertissement avant le premier envoi cloud. */
    public void setBackupWarningAccepted(boolean value) {
        preferences.edit().putBoolean("backup_warning_seen", value).apply();
    }
}

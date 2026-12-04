package com.ayoubadoini.documind.util;

public final class AppLockSession {
    private static boolean unlocked;
    private static boolean promptVisible;

    private AppLockSession() { }

    /** Indique si un deverrouillage est requis pour cette reprise. */
    public static synchronized boolean requiresUnlock(PrefsManager prefs) {
        if (prefs.getPinHash().isEmpty()) {
            unlocked = true;
            promptVisible = false;
            return false;
        }
        if (AppStateTracker.wasBackgroundForOneMinute()) unlocked = false;
        return !unlocked && !promptVisible;
    }

    /** Marque l'ecran de deverrouillage comme deja affiche. */
    public static synchronized void markPromptVisible() {
        promptVisible = true;
    }

    /** Valide la session et reinitialise le delai d'arriere-plan. */
    public static synchronized void markUnlocked() {
        unlocked = true;
        promptVisible = false;
        AppStateTracker.clearBackgroundTime();
    }

    /** Reinitialise l'etat temporaire apres un PIN desactive. */
    public static synchronized void clear() {
        unlocked = true;
        promptVisible = false;
    }
}

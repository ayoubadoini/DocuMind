package com.ayoubadoini.documind.util;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import com.ayoubadoini.documind.data.NetworkMonitor;
import com.ayoubadoini.documind.util.PrefsManager;
import com.ayoubadoini.documind.util.ThemeHelper;

public class AppStateTracker extends Application implements Application.ActivityLifecycleCallbacks {
    private static int startedActivities;
    private static long backgroundAt;

    /** Enregistre le suivi global du passage premier plan/arriere-plan. */
    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(this);
        NetworkMonitor.register(this);
        ThemeHelper.apply(this, new PrefsManager(this).getThemeMode());
    }

    /** Compte les activites visibles par l'utilisateur. */
    @Override
    public void onActivityStarted(Activity activity) {
        startedActivities++;
        if (startedActivities > 0) backgroundAt = 0L;
    }

    /** Demarre le delai de verrouillage quand l'application quitte le premier plan. */
    @Override
    public void onActivityStopped(Activity activity) {
        startedActivities = Math.max(0, startedActivities - 1);
        if (startedActivities == 0) backgroundAt = System.currentTimeMillis();
    }

    /** Indique si l'application est restee en arriere-plan au moins une minute. */
    public static boolean wasBackgroundForOneMinute() {
        return backgroundAt > 0L && System.currentTimeMillis() - backgroundAt >= 60_000L;
    }

    /** Efface l'heure de retour apres un deverrouillage valide. */
    public static void clearBackgroundTime() {
        backgroundAt = 0L;
    }

    /** Callback de creation sans etat a suivre. */
    @Override public void onActivityCreated(Activity activity, Bundle state) { }
    /** Callback de reprise sans etat a suivre. */
    @Override public void onActivityResumed(Activity activity) { }
    /** Callback de pause sans etat a suivre. */
    @Override public void onActivityPaused(Activity activity) { }
    /** Callback de sauvegarde sans etat a suivre. */
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) { }
    /** Callback de destruction sans etat a suivre. */
    @Override public void onActivityDestroyed(Activity activity) { }
}

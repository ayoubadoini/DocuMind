package com.ayoubadoini.documind.data;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

public final class NetworkMonitor {
    private static volatile boolean connected;

    private NetworkMonitor() { }

    /** Enregistre les changements de reseau et initialise leur etat valide. */
    public static void register(Context context) {
        ConnectivityManager manager = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) return;
        connected = hasValidatedInternet(manager.getActiveNetwork(), manager);
        manager.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
            /** Actualise l'etat apres la negociation des capacites internet. */
            @Override
            public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities) {
                connected = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            }

            /** Recontrole le reseau actif lorsque le reseau courant disparait. */
            @Override
            public void onLost(Network network) {
                connected = hasValidatedInternet(manager.getActiveNetwork(), manager);
            }
        });
    }

    /** Retourne l'etat de connectivite internet valide. */
    public static boolean isConnected() {
        return connected;
    }

    /** Verifie les capacites du reseau actif sans effectuer de requete bloquante. */
    private static boolean hasValidatedInternet(Network network, ConnectivityManager manager) {
        if (network == null) return false;
        NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
        return capabilities != null
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }
}

package com.ayoubadoini.documind.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;

import com.ayoubadoini.documind.data.StatsRepository;

public class StatsViewModel extends AndroidViewModel {
    public final MutableLiveData<StatsRepository.Snapshot> snapshot = new MutableLiveData<>();
    public final MutableLiveData<Exception> error = new MutableLiveData<>();
    private final StatsRepository repository;

    /** Conserve les statistiques chargees pendant les rotations d'ecran. */
    public StatsViewModel(@NonNull Application application) {
        super(application);
        repository = new StatsRepository(application);
    }

    /** Charge une fois les donnees reelles de la base locale. */
    public void load() {
        if (snapshot.getValue() != null) return;
        repository.load(snapshot::postValue, error::postValue);
    }

    /** Libere le repository lorsque l'ecran est definitivement ferme. */
    @Override
    protected void onCleared() {
        repository.close();
    }
}

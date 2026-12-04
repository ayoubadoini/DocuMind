package com.ayoubadoini.documind.model;

public class Reminder {
    private final int id;
    private final int documentId;
    private final String title;
    private final long triggerAt;
    private final String workId;

    /** Construit un rappel persiste lie a un document local. */
    public Reminder(int id, int documentId, String title, long triggerAt, String workId) {
        this.id = id;
        this.documentId = documentId;
        this.title = title;
        this.triggerAt = triggerAt;
        this.workId = workId;
    }

    /** Retourne l'identifiant SQLite du rappel. */
    public int getId() { return id; }
    /** Retourne le document local cible. */
    public int getDocumentId() { return documentId; }
    /** Retourne le titre presente dans la liste des rappels. */
    public String getTitle() { return title; }
    /** Retourne l'heure de declenchement Unix. */
    public long getTriggerAt() { return triggerAt; }
    /** Retourne l'identifiant de la tache WorkManager. */
    public String getWorkId() { return workId; }
}

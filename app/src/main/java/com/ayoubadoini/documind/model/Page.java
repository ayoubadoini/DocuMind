package com.ayoubadoini.documind.model;

import java.io.Serializable;

public class Page implements Serializable {
    private int id;
    private int docId;
    private String fichier;
    private int ordre;

    /** Construit une page ordonnee dans un document. */
    public Page(int id, int docId, String fichier, int ordre) {
        this.id = id;
        this.docId = docId;
        this.fichier = fichier;
        this.ordre = ordre;
    }

    /** Retourne l'identifiant SQLite de la page. */
    public int getId() { return id; }
    /** Retourne l'identifiant du document parent. */
    public int getDocId() { return docId; }
    /** Retourne le nom du fichier prive. */
    public String getFichier() { return fichier; }
    /** Retourne la position de la page dans le document. */
    public int getOrdre() { return ordre; }
}

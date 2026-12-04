package com.ayoubadoini.documind.model;

import java.io.Serializable;

public class InfoExtraite implements Serializable {
    private int id;
    private int docId;
    private String type;
    private String valeur;

    /** Construit une information extraite associee a un document. */
    public InfoExtraite(int id, int docId, String type, String valeur) {
        this.id = id;
        this.docId = docId;
        this.type = type;
        this.valeur = valeur;
    }

    /** Retourne l'identifiant SQLite de l'information. */
    public int getId() { return id; }
    /** Retourne l'identifiant du document parent. */
    public int getDocId() { return docId; }
    /** Retourne le type canonique de l'information. */
    public String getType() { return type; }
    /** Retourne la valeur detectee et masquee si necessaire. */
    public String getValeur() { return valeur; }
}

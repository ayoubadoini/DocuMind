package com.ayoubadoini.documind.model;

import java.io.Serializable;

public class Categorie implements Serializable {
    private int id;
    private String nom;
    private int couleurIndex;
    private boolean parDefaut;

    /** Construit une categorie persistee. */
    public Categorie(int id, String nom, int couleurIndex, boolean parDefaut) {
        this.id = id;
        this.nom = nom;
        this.couleurIndex = couleurIndex;
        this.parDefaut = parDefaut;
    }

    /** Retourne l'identifiant SQLite de la categorie. */
    public int getId() { return id; }
    /** Retourne le nom localise ou personnalise. */
    public String getNom() { return nom; }
    /** Retourne l'index de couleur autorise. */
    public int getCouleurIndex() { return couleurIndex; }
    /** Indique si la categorie appartient au jeu initial. */
    public boolean isParDefaut() { return parDefaut; }
    /** Modifie le nom de la categorie. */
    public void setNom(String nom) { this.nom = nom; }
}

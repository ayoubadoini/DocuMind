package com.ayoubadoini.documind.model;

import java.io.Serializable;

public class Document implements Serializable {
    private int id;
    private String titre;
    private int categorieId;
    private String langue;
    private String texte;
    private String resume;
    private int nbPages;
    private String dateCreation;
    private boolean favori;

    /** Construit un document complet a partir des champs persistants. */
    public Document(int id, String titre, int categorieId, String langue, String texte,
                    String resume, int nbPages, String dateCreation, boolean favori) {
        this.id = id;
        this.titre = titre;
        this.categorieId = categorieId;
        this.langue = langue;
        this.texte = texte;
        this.resume = resume;
        this.nbPages = nbPages;
        this.dateCreation = dateCreation;
        this.favori = favori;
    }

    /** Retourne l'identifiant SQLite du document. */
    public int getId() { return id; }
    /** Retourne le titre affiche du document. */
    public String getTitre() { return titre; }
    /** Retourne l'identifiant de categorie associe. */
    public int getCategorieId() { return categorieId; }
    /** Retourne le code de langue du document. */
    public String getLangue() { return langue; }
    /** Retourne le texte OCR ou saisi localement. */
    public String getTexte() { return texte; }
    /** Retourne le resume extractif enregistre. */
    public String getResume() { return resume; }
    /** Retourne le nombre de pages associees. */
    public int getNbPages() { return nbPages; }
    /** Retourne la date de creation formatee. */
    public String getDateCreation() { return dateCreation; }
    /** Indique si le document est favori. */
    public boolean isFavori() { return favori; }
    /** Modifie le titre du document. */
    public void setTitre(String titre) { this.titre = titre; }
    /** Modifie la categorie associee. */
    public void setCategorieId(int categorieId) { this.categorieId = categorieId; }
    /** Met a jour le resume du document. */
    public void setResume(String resume) { this.resume = resume; }
    /** Met a jour l'etat favori du document. */
    public void setFavori(boolean favori) { this.favori = favori; }
}

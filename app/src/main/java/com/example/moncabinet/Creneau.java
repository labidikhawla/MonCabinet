package com.example.moncabinet;

// Une ligne de l'agenda du medecin : une heure du jour selectionne.
// Le statut affiche n'est pas une colonne de la base : il est calcule par la requete
// (creneau ferme, deja reserve par un autre patient, reserve par moi, ou libre).
public class Creneau {

    public static final String LIBRE = "LIBRE";
    public static final String PRIS = "PRIS";
    public static final String BLOQUE = "BLOQUE";
    public static final String MIEN = "MIEN";

    private long id;
    private String jour;
    private String heure;
    private String statut;
    private long rendezVousId;
    private String patient;
    private String motif;

    public Creneau(long id, String jour, String heure, String statut,
                   long rendezVousId, String patient, String motif) {
        this.id = id;
        this.jour = jour;
        this.heure = heure;
        this.statut = statut;
        this.rendezVousId = rendezVousId;
        this.patient = patient;
        this.motif = motif;
    }

    public long getId() {
        return id;
    }

    public String getJour() {
        return jour;
    }

    public String getHeure() {
        return heure;
    }

    public String getStatut() {
        return statut;
    }

    public long getRendezVousId() {
        return rendezVousId;
    }

    public String getPatient() {
        return patient;
    }

    public String getMotif() {
        return motif;
    }

    public boolean estLibre() {
        return LIBRE.equals(statut);
    }

    // Le libelle visible dans la cellule de la GridView.
    public String getLibelle() {
        return heure;
    }
}

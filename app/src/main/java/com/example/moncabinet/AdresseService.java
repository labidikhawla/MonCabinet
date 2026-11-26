package com.example.moncabinet;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

// Couche reseau de l'application.
//
// L'API utilisee est Nominatim, le moteur de geocodage d'OpenStreetMap :
// il transforme un nom de lieu en coordonnees GPS, sans cle d'api et gratuitement.
//   Appel 1 : https://nominatim.openstreetmap.org/search?q=Sidi Bouzid&format=jsonv2
//   Appel 2 : le meme service pour la wilaya du patient, puis calcul de la distance.
// L'URL OpenStreetMap construite ensuite sert a afficher l'itineraire dans une WebView.
public class AdresseService {

    // Nominatim exige un User-Agent identifiable : sans lui, le serveur repond 403.
    private static final String USER_AGENT = "MonCabinet/1.0 (projet etudiant Android)";
    private static final String URL_RECHERCHE = "https://nominatim.openstreetmap.org/search";

    // L'adresse reelle du cabinet, commune a tous les patients.
    public static final String ADRESSE_CABINET = "Docteur Abd Raouf Rachdi, Médecin généraliste, Sidi Bouzid, Tunisie";
    public static final String TELEPHONE_CABINET = "+216 98 45 12 30";

    // Le nom du medecin n'existe pas dans OpenStreetMap : la requete complete renvoie [].
    // On geocode la ville, et on garde l'adresse du praticien pour l'affichage.
    private static final String REQUETE_CABINET = "Sidi Bouzid, Tunisie";

    private static Lieu cabinet;
    private static String derniereUrlJson = urlRecherche(REQUETE_CABINET);
    private static String derniereReponseBrute;
    // L'ecran « Reponse JSON » affiche la provenance de ce qu'il montre :
    // reseau a l'instant, ou memoire de l'app. Sans cela, impossible de le prouver a l'oral.
    private static String heureAppelReel;
    private static boolean vientDuCache;

    public static class LieuIntrouvable extends IOException {
        LieuIntrouvable() {
            super("Adresse introuvable");
        }
    }

    public static class ErreurReseau extends IOException {
        ErreurReseau(Throwable cause) {
            super("Serveur injoignable", cause);
        }
    }

    // A appeler depuis un Thread : une requete HTTP bloquante casse le fil UI.
    public static Lieu chercher(String texte) throws IOException {
        String url = urlRecherche(texte);
        derniereUrlJson = url;
        try {
            String corps = lire(url);
            garderReponseReseau(corps);
            JSONArray resultats = new JSONArray(corps);
            if (resultats.length() == 0) throw new LieuIntrouvable();
            JSONObject lieu = resultats.optJSONObject(0);
            return new Lieu(nomCourt(lieu.optString("display_name"), texte),
                    lieu.optString("display_name"),
                    lieu.optDouble("lat"),
                    lieu.optDouble("lon"));
        } catch (JSONException e) {
            // Une reponse correcte mais vide ou mal formee n'est pas une panne reseau.
            throw new LieuIntrouvable();
        }
    }

    public static Lieu cabinet() throws IOException {
        if (cabinet == null) {
            Lieu ville = chercher(REQUETE_CABINET);
            cabinet = new Lieu("Cabinet du Dr Rachdi", ADRESSE_CABINET,
                    ville.getLatitude(), ville.getLongitude());
        }
        return cabinet;
    }

    public static String urlReponseApi() {
        return derniereUrlJson;
    }

    // Le corps de la derniere reponse est garde en memoire : l'ecran « Reponse JSON » l'affiche
    // sans rappeler le serveur, donc instantanement et meme sans connexion.
    // Nominatim n'autorise qu'un appel par seconde : le cache n'est pas un luxe.
    public static String reponseBrute() throws IOException {
        if (derniereReponseBrute != null) {
            vientDuCache = true;
            return derniereReponseBrute;
        }
        String corps = lire(derniereUrlJson);
        garderReponseReseau(corps);
        return corps;
    }

    private static void garderReponseReseau(String corps) {
        derniereReponseBrute = corps;
        vientDuCache = false;
        heureAppelReel = new SimpleDateFormat("HH:mm:ss", Locale.FRANCE).format(new Date());
    }

    public static boolean vientDuCache() {
        return vientDuCache;
    }

    // "11:14:32", ou vide si aucun appel reel n'a encore eu lieu dans cette session.
    public static String heureAppelReel() {
        return heureAppelReel == null ? "" : heureAppelReel;
    }

    // Le texte libre doit etre encode ("Sidi Bouzid, Tunisie" contient une virgule et des espaces).
    private static String urlRecherche(String texte) {
        try {
            return URL_RECHERCHE + "?q=" + URLEncoder.encode(texte, "UTF-8")
                    + "&format=jsonv2&limit=1&countrycodes=tn&accept-language=fr";
        } catch (UnsupportedEncodingException e) {
            // UTF-8 est garanti par la plateforme : ce bloc ne peut pas se produire.
            throw new IllegalStateException(e);
        }
    }

    // Page de calcul d'itineraire d'OpenStreetMap : depart (le patient) -> arrivee (le cabinet).
    public static String urlItineraire(Lieu depart, Lieu arrivee) {
        return "https://www.openstreetmap.org/directions?engine=fossgis_osrm_car&route="
                + depart.getCoordonnees() + ";" + arrivee.getCoordonnees();
    }

    // Distance a vol d'oiseau, en km, par la formule de haversine.
    public static double distanceKm(Lieu a, Lieu b) {
        double rayonTerre = 6371.0;
        double ecartLat = Math.toRadians(b.getLatitude() - a.getLatitude());
        double ecartLon = Math.toRadians(b.getLongitude() - a.getLongitude());
        double x = Math.sin(ecartLat / 2) * Math.sin(ecartLat / 2)
                + Math.cos(Math.toRadians(a.getLatitude())) * Math.cos(Math.toRadians(b.getLatitude()))
                * Math.sin(ecartLon / 2) * Math.sin(ecartLon / 2);
        return rayonTerre * 2 * Math.atan2(Math.sqrt(x), Math.sqrt(1 - x));
    }

    // Le display_name de Nominatim est long ("Sidi Bouzid, Tunisie") : on garde le debut.
    private static String nomCourt(String displayName, String saisi) {
        String premier = displayName.split(",")[0].trim();
        return premier.isEmpty() ? saisi : premier;
    }

    private static String lire(String urlTexte) throws IOException {
        HttpURLConnection connexion = (HttpURLConnection) new URL(urlTexte).openConnection();
        // Le lien mobile met jusqu'a 2 s a etablir la connexion : des timeouts courts
        // font echouer une requete pourtant valide.
        connexion.setConnectTimeout(15000);
        connexion.setReadTimeout(20000);
        connexion.setRequestProperty("User-Agent", USER_AGENT);
        connexion.setRequestProperty("Accept", "application/json");
        try {
            int code = connexion.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("Le serveur a repondu " + code);
            }
            InputStream entree = connexion.getInputStream();
            ByteArrayOutputStream sortie = new ByteArrayOutputStream();
            byte[] tampon = new byte[4096];
            int lus;
            while ((lus = entree.read(tampon)) != -1) sortie.write(tampon, 0, lus);
            entree.close();
            return sortie.toString("UTF-8");
        } catch (IOException e) {
            throw new ErreurReseau(e);
        } finally {
            connexion.disconnect();
        }
    }

    // Le nombre de kilometres, arrondi a l'unite ("27 km").
    public static String distanceFormatee(double km) {
        return String.format(Locale.FRANCE, "%.0f km", km);
    }
}

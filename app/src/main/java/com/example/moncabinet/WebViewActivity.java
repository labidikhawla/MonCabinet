package com.example.moncabinet;

import android.content.res.Configuration;
import android.os.Bundle;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

// Affiche la reponse de l'API (JSON) ou la carte OpenStreetMap.
public class WebViewActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_web_view);

        final WebView webView = findViewById(R.id.myWebView);
        String url = getIntent().getStringExtra("url");
        if (url == null) url = AdresseService.urlReponseApi();

        // openstreetmap.org dessine sa carte en JavaScript : sans cette ligne, la page reste vide.
        // L'URL n'est jamais saisie par l'utilisateur : elle est construite par AdresseService,
        // uniquement sur un domaine https de confiance.
        webView.getSettings().setJavaScriptEnabled(true);

        TextView titre = findViewById(R.id.txtWebViewTitre);
        Button btnRetour = findViewById(R.id.btnRetourDoc);
        btnRetour.setOnClickListener(v -> finish());

        if (url.contains("directions")) {
            titre.setText("Itinéraire vers le cabinet (OpenStreetMap)");
            // loadUrl() : page distante dessinee par le serveur.
            webView.loadUrl(url);
            return;
        }

        titre.setText("Réponse de l'API Nominatim, expliquée");
        afficherReponseApi(webView);
    }

    // Le JSON arrive sur une seule ligne, illisible : on le resume champ par champ,
    // puis on le montre en entier et indente, pour rester la preuve de l'appel reel.
    private void afficherReponseApi(final WebView webView) {
        // Le contenu est en general deja en memoire : ce premier ecran ne reste visible
        // que lorsque l'app n'a pas encore parle au serveur.
        webView.loadDataWithBaseURL(null, page("<h2>Chargement de la réponse…</h2>"),
                "text/html; charset=utf-8", "utf-8", null);
        new Thread(() -> {
            String contenu;
            try {
                // Le drapeau « cache ou reseau » se decide dans reponseBrute() : a lire juste apres.
                String json = AdresseService.reponseBrute();
                contenu = pageExplicative(json, AdresseService.vientDuCache(),
                        AdresseService.heureAppelReel());
            } catch (Exception e) {
                String raison = e.getMessage() == null ? e.toString() : e.getMessage();
                contenu = page("<h2>Réponse illisible</h2><p>" + chapper(raison)
                        + "</p><p>Le serveur n'a pas repondu : verifie la connexion, puis refais "
                        + "un appel « Itinéraire » pour recuperer une reponse.</p>");
            }
            final String html = contenu;
            runOnUiThread(() ->
                    // loadDataWithBaseURL : contenu fabrique par l'app, pas une page distante.
                    webView.loadDataWithBaseURL(null, html, "text/html; charset=utf-8", "utf-8", null));
        }).start();
    }

    private String pageExplicative(String jsonBrut, boolean enCache, String heureAppel) throws Exception {
        JSONArray resultats = new JSONArray(jsonBrut);
        StringBuilder corps = new StringBuilder();

        // La provenance affichee ici est ce que l'etudiant doit pouvoir demontrer a l'oral :
        // soit le serveur vient de repondre, soit l'app relit sa propre memoire.
        String bandeau = enCache
                ? "Réponse lue dans le <b>cache de l'app</b> — le serveur n'a <b>pas</b> été rappelé."
                + (heureAppel.isEmpty() ? "" : " Dernier appel réel à <b>" + heureAppel + "</b>.")
                : "Le serveur <b>vient de répondre</b> à cet appel (" + heureAppel + ").";
        corps.append("<p class=\"src ").append(enCache ? "cache" : "reseau").append("\">")
                .append(bandeau)
                .append("<span class=s>Un seul appel par seconde est toléré par Nominatim : ")
                .append(enCache
                        ? "la réponse déjà reçue est gardée en mémoire, l'écran s'ouvre donc instantanément, même sans connexion."
                        : "la réponse est ensuite gardée en mémoire, un second clic ne rappelle pas le serveur.")
                .append("</span></p>");

        corps.append("<h2>1. La requête envoyée par l'app</h2>")
                .append("<p class=url>").append(chapper(AdresseService.urlReponseApi())).append("</p>")
                .append("<p>Un seul <b>GET</b>, sans clé d'api. Le serveur est celui d'OpenStreetMap.</p>");

        corps.append("<h2>2. Ce que le serveur a répondu</h2>");
        if (resultats.length() == 0) {
            corps.append("<p>Réponse vide <b>[]</b> : Nominatim ne connait pas ce lieu. " +
                    "L'app affiche alors « ville introuvable » au lieu d'inventer des coordonnées.</p>");
        } else {
            JSONObject lieu = resultats.getJSONObject(0);
            corps.append("<table>")
                    .append(ligne("display_name", lieu.optString("display_name"),
                            "le lieu trouvé, lu de la gauche vers la droite : ville, région, pays"))
                    .append(ligne("lat", lieu.optString("lat"),
                            "latitude du point — <b>la seule valeur que l'app retient</b>"))
                    .append(ligne("lon", lieu.optString("lon"),
                            "longitude du point — la 2<sup>e</sup> valeur retenue"))
                    .append(ligne("importance", lieu.optString("importance"),
                            "0,5 = lieu bien connu ; sert à départager deux villes du même nom"))
                    .append("</table>")
                    .append("<p>lat + lon servent ensuite à deux choses : la <b>distance</b> " +
                            "entre le patient et le cabinet (formule de haversine), et l'<b>URL de " +
                            "l'itinéraire</b> ouverte dans la carte.</p>");
        }

        corps.append("<h2>3. Le JSON brut, tel que reçu</h2>")
                .append("<pre>").append(chapper(resultats.toString(2))).append("</pre>");

        return page(corps.toString());
    }

    private String ligne(String champ, String valeur, String sens) {
        return "<tr><td class=c>" + champ + "</td><td class=v>" + chapper(valeur)
                + "</td><td>" + sens + "</td></tr>";
    }

    private String page(String contenu) {
        boolean sombre = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        String fond = sombre ? "#101418" : "#ffffff";
        String texte = sombre ? "#e6e6e6" : "#1a1a1a";
        String bord = sombre ? "#2b333b" : "#dcdcdc";
        return "<!doctype html><html lang=fr><head><meta charset=utf-8>"
                + "<meta name=viewport content='width=device-width, initial-scale=1'>"
                + "<style>body{font-family:sans-serif;font-size:15px;line-height:1.5;background:"
                + fond + ";color:" + texte + ";padding:14px;margin:0}"
                + "h2{font-size:16px;margin:22px 0 8px}"
                + "table{border-collapse:collapse;width:100%}"
                + "td{border:1px solid " + bord + ";padding:7px;vertical-align:top}"
                + "td.c{font-family:monospace;white-space:nowrap}"
                + "td.v{font-weight:bold}"
                + ".url{font-family:monospace;font-size:13px;word-break:break-all;color:#0f766e}"
                + ".src{border-left:6px solid;padding:10px 12px;margin:0 0 18px;font-size:14px}"
                + ".src.reseau{border-color:#0E6B59;background:#E7F6EF;color:#0B4A3A}"
                + ".src.cache{border-color:#E9A23B;background:#FDF3E3;color:#7A4E0E}"
                + ".src .s{display:block;font-size:12px;font-weight:normal;margin-top:5px;color:"
                + (sombre ? "#b9c2cb" : "#55606b") + "}"
                + "pre{background:" + (sombre ? "#0a0d10" : "#f4f4f4") + ";padding:10px;overflow-x:auto;"
                + "font-size:12px;white-space:pre-wrap;word-break:break-all;border:1px solid " + bord + "}"
                + "</style></head><body>" + contenu + "</body></html>";
    }

    // Le JSON peut contenir des < et des > : sans echappement, le WebView les prendrait
    // pour des balises et la page s'afficherait coupée.
    private String chapper(String texte) {
        if (texte == null) return "";
        return texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}

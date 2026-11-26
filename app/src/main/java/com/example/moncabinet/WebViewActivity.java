package com.example.moncabinet;

import android.os.Bundle;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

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
        // loadUrl() : page distante, contrairement a loadData() qui affiche un HTML fourni par l'app.
        webView.loadUrl(url);

        TextView titre = findViewById(R.id.txtWebViewTitre);
        if (titre != null) titre.setText(url.contains("directions")
                ? "Itinéraire vers le cabinet (OpenStreetMap)"
                : "Réponse brute de l'API Nominatim");

        Button btnRetour = findViewById(R.id.btnRetourDoc);
        btnRetour.setOnClickListener(v -> finish());
    }
}

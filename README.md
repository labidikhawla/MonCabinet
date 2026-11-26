# Mon Cabinet — Android (Java / XML)

Application de **prise de rendez-vous pour un cabinet médical** : le docteur **Abd Raouf
Rachdi, médecin généraliste à Sidi Bouzid**. Aujourd'hui, la secrétaire (Khawla) répond au
téléphone, note les rendez-vous sur un cahier et oublie des patients. L'application remplace
ce cahier : le **patient** voit les créneaux réels et réserve sans appeler, la **secrétaire**
ouvre l'agenda, ferme des créneaux et annule.

-LANGAGE : Java 11, interfaces en XML, Android Studio (AGP 9.4.1, Gradle 9.6.0)
-SDK : compileSdk / targetSdk 37, minSdk 24
-DÉPENDANCES : aucune dépendance tierce (AppCompat + Material seulement) → build hors ligne possible

## Fonctionnalités

| Rôle | Écran | Ce que ça fait |
|---|---|---|
| tous | `MainActivity` | Connexion (e-mail + mot de passe) et bascule clair / sombre |
| USER | `RegisterActivity` | Inscription patient : nom, e-mail, téléphone, wilaya |
| USER | `PatientDashboardActivity` | Journée (GridView) puis créneaux (GridView + `BaseAdapter`), réservation avec motif |
| USER | `MesRendezVousActivity` | Ses rendez-vous (`ListView`), annulation, appel du cabinet |
| USER | `PatientDashboardActivity` | « Itinéraire » → carte OpenStreetMap, « Réponse JSON » → `WebView` |
| ADMIN | `AdminDashboardActivity` | Rendez-vous du jour, annulation, fermeture d'un créneau, liste des patients |

## Sécurité des comptes (`CabinetDbHelper`)

- mot de passe **jamais stocké** : sel aléatoire 16 octets (`SecureRandom`) +
  `PBKDF2WithHmacSHA256`, **120 000 itérations**, 256 bits, le tout en Base64 ;
- comparaison des hachés en **temps constant** (XOR) pour ne pas fuiter la position du
  premier caractère différent ;
- `email TEXT NOT NULL COLLATE NOCASE UNIQUE` : un compte par adresse, majuscules confondues ;
- `role TEXT NOT NULL CHECK (role IN ('ADMIN','USER'))` : le rôle est borné par la base ;
- le rôle ADMIN est créé par `onCreate()`, **l'inscription force USER** ;
- `AdminDashboardActivity` revérifie le rôle reçu : appeler l'`Intent` directement ferme l'écran.

## Anti double-booking

`rendez_vous.creneau_id INTEGER NOT NULL UNIQUE` : un créneau ne peut porter qu'une
reservation. La réservation s'exécute dans une **transaction** (`beginTransaction` /
`setTransactionSuccessful`), et le statut affiché (libre / pris / fermé / le mien) est
**calculé par une jointure**, jamais stocké — une seule source de vérité.

## API externe

**Nominatim** (géocodage OpenStreetMap), sans clé d'API :

```
https://nominatim.openstreetmap.org/search?q=Sidi+Bouzid&format=jsonv2&limit=1&countrycodes=tn
```

- un **User-Agent** est envoyé : Nominatim répond `403 Forbidden` sans identification ;
- une seconde de pause est respectée entre deux requêtes (règle d'utilisation du service) ;
- timeouts 15 s / 20 s, calibrés sur la latence réelle du réseau mobile (mesurée 1,1 à 2,1 s) ;
- l'appelle est faite dans un `Thread` (sinon `NetworkOnMainThreadException`) ;
- les deux coordonnées obtenues servent à calculer la distance (formule de haversine) puis
  l'URL `https://www.openstreetmap.org/directions?...` affichée dans une `WebView`.

Limite vérifiée sur le terrain : OpenStreetMap ne géocode pas les adresses tunisiennes au niveau de
la rue (`Avenue Habib Bourguiba, Sidi Bouzid` répond `[]`). L'application géocode donc la **ville**
du cabinet et garde son adresse complète pour l'affichage. La distance affichée est celle du vol
d'oiseau (25 km entre Regueb et Sidi Bouzid) ; la page OpenStreetMap affiche la distance routière
calculée par OSRM (39 km) — les deux mesures sont justes et ne disent pas la même chose.

## Thème clair / sombre

`values/colors.xml` et `values-night/colors.xml` portent **les mêmes noms** de couleurs avec des
valeurs différentes ; les drawables des créneaux pointent ces noms. La préférence est lue dans
`SharedPreferences` **avant** `setContentView()`, puis `AppCompatDelegate.setDefaultNightMode()`
est appliqué — sinon l'écran s'affiche en clair et clignote.

## Construire

```
./gradlew assembleDebug --offline
```

L'APK est produit dans `app/build/outputs/apk/debug/app-debug.apk`, livrée dans `livrable/`.

## Comptes de démonstration

| Rôle | E-mail | Mot de passe |
|---|---|---|
| Secrétariat (ADMIN) | `secretaire@cabinet.tn` | `Cabinet2026!` |
| Patient (USER) | `ahmed@gmail.com` | `Patient123!` |

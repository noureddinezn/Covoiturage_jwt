# Plateforme de covoiturage

API REST Spring Boot pour publier des trajets avec plusieurs arrêts et réserver des places. Java 17, Maven et Docker Compose sont nécessaires pour le démarrage local complet. Les tests Maven utilisent H2 et peuvent s’exécuter sans Docker.

## Démarrer en local

Dans PowerShell, depuis la racine du dépôt, choisissez le mot de passe PostgreSQL et générez une clé JWT locale. Conservez ces variables dans l’environnement de lancement de l’API.

```powershell
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Mot de passe PostgreSQL local' -AsSecureString)).Password
$jwtKeyBytes = New-Object byte[] 32
$jwtRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$jwtRandom.GetBytes($jwtKeyBytes)
$jwtRandom.Dispose()
$env:JWT_SECRET = [Convert]::ToBase64String($jwtKeyBytes)
$env:DB_USER = "postgres"
$env:APP_ENV = 'local'

docker compose config --quiet
docker compose up -d
mvn spring-boot:run
```

- API sur port 8083, PostgreSQL sur 5436, Elasticsearch sur 9200, Logstash sur 5000 et Kibana sur 5601. Les ports Docker sont liés à l’interface locale.
- Pour démarrer seulement la base, utilisez `docker compose up -d postgres`. L’API écrit aussi ses journaux sur la console.
- Pour IntelliJ, définissez `DB_PASSWORD` et `JWT_SECRET` dans l’environnement de la configuration `Main`. `APP_ENV` est facultative et vaut `local` par défaut.
- Sur un volume PostgreSQL déjà initialisé, changer `DB_PASSWORD` dans Compose ne change pas le mot de passe en base. Mettez à jour le rôle PostgreSQL existant si nécessaire.
- Lancez `mvn test` pour la suite complète ou `mvn '-Dtest=JwtAuthenticationIntegrationTest' test` pour le parcours JWT et les contrôles d’accès.

## Comptes de test et collection Postman

Sur une **base locale de test**, lancez d’abord l’API pour créer les tables. Dans un deuxième terminal, choisissez un mot de passe dédié aux quatre comptes fictifs. Transmettez-le à PostgreSQL via une variable d’environnement.

```powershell
$env:BRIEF_TEST_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Mot de passe des comptes fictifs' -AsSecureString)).Password
docker exec -it -e BRIEF_TEST_PASSWORD covoiturage_postgres psql -U postgres -d platforme_covoiturage
```

Collez ces instructions dans `psql`.

```sql
\getenv fixture_password BRIEF_TEST_PASSWORD
CREATE EXTENSION IF NOT EXISTS pgcrypto;
INSERT INTO utilisateurs (email, password, role, enabled)
SELECT fixture.email, crypt(:'fixture_password', gen_salt('bf', 10)), fixture.role, true
FROM (VALUES
  ('driver.a@brief.test', 'CONDUCTEUR'),
  ('driver.b@brief.test', 'CONDUCTEUR'),
  ('passenger.a@brief.test', 'PASSAGER'),
  ('passenger.b@brief.test', 'PASSAGER')
) AS fixture(email, role)
ON CONFLICT (email) DO NOTHING;
\unset fixture_password
\q
```

Importez la [collection v2.1](postman/covoiturage-brief-tests.postman_collection.json) et l’[environnement local](postman/local.postman_environment.json). Sélectionnez cet environnement, puis préparez les données suivantes avec les routes ci-dessous.

| Étape | Compte et opération | Variables Postman à remplir |
|---|---|---|
| 1 | Pour chaque compte, utilisez `POST /api/auth/login` et placez le JWT obtenu dans l’en-tête Bearer des requêtes de préparation. | `driverEmail` = `driver.a@brief.test`, `passengerEmail` = `passenger.a@brief.test`, `driverPassword` et `passengerPassword` = mot de passe fictif. |
| 2 | Créez les deux profils conducteur et les deux profils passager. Donnez aux conducteurs un nom contenant `Brief` et utilisez des permis et téléphones distincts. | `foreignDriverProfileId` = ID du profil de B. `otherPassengerProfileId` = ID du profil passager B. |
| 3 | Chaque conducteur crée un véhicule avec une immatriculation distincte, puis publie un trajet Rabat → Casablanca avec deux arrêts aux dates futures de l’environnement. | `ownTripId` = trajet A. `foreignTripId` et `foreignVehicleId` = trajet et véhicule B. `foreignStopId` et `foreignArrivalStopId` = arrêts de départ et d’arrivée du trajet B. `ownStopId` = arrêt de départ du trajet A. |
| 4 | Le passager B réserve une place sur le trajet B. Laissez au moins une place libre pour que le trajet reste visible dans la recherche. | `foreignReservationId` = ID de la réservation B. |
| 5 | Après un login local valide, copiez un JWT dans `expiredAccessToken` et laissez passer ses 15 minutes de validité avant de lancer le Runner. | `expiredAccessToken` contient ce JWT expiré et la collection récupère un JWT frais à l’étape 01. |

Lancez toute la collection dans l’ordre. Le Runner enchaîne le login, la rotation, la révocation et les vérifications de rôles et de propriétaires. Les tokens des requêtes sont enregistrés dans les variables de collection. Gardez ces valeurs localement et effacez-les après les tests. Le client HTTP peut tronquer l’espace terminal de `Bearer` suivi d?un espace, auquel cas le serveur voit `Bearer` et renvoie également le `401` attendu.

## Routes et rôles

Les routes protégées prennent `Authorization: Bearer <accessToken>`. Les trois routes d’authentification sont publiques au sens HTTP. Le refresh et le logout exigent le refresh token dans le corps JSON.

| Méthode et route | Rôle et périmètre | Succès |
|---|---|---|
| `POST /api/auth/login` | Public, email et mot de passe du compte | `200`, tokens |
| `POST /api/auth/refresh` | Public, refresh token actif | `200`, nouveaux tokens |
| `POST /api/auth/logout` | Public, refresh token à révoquer | `204` |
| `GET /` | Les deux rôles | `200` |
| `GET /api/conducteurs?q=...`, `GET /api/passagers?q=...` | Les deux rôles. Recherche facultative par nom ou prénom | `200`, résumés |
| `POST /api/conducteurs`, `POST /api/passagers` | Rôle du profil créé, pour son propre compte | `201` |
| `GET, PUT, DELETE /api/conducteurs/{id}` ou `/api/passagers/{id}` | Propriétaire du profil | `200` ou `204` |
| `GET, POST /api/vehicules`, `GET, PUT, DELETE /api/vehicules/{id}` | Conducteur, véhicules du compte | `200`, `201` ou `204` |
| `GET /api/trajets`, `GET /api/trajets/{id}`, `GET /api/trajets/recherche?villeDepart=Rabat&villeArrivee=Casablanca` | Conducteur sur ses trajets. Passager sur les trajets consultables. La recherche vise les trajets publiés | `200` |
| `POST /api/trajets`, `PUT, DELETE /api/trajets/{id}` | Conducteur sur ses trajets | `200`, `201` ou `204` |
| `PATCH /api/trajets/{id}/terminer`, `PATCH /api/trajets/{id}/annuler` | Conducteur sur ses trajets | `200` ou `204` |
| `GET /api/points-arret`, `GET /api/points-arret/{id}`, `GET /api/points-arret/trajet/{trajetId}` | Conducteur sur les arrêts de ses trajets. Passager en lecture | `200` |
| `POST /api/points-arret`, `PUT, DELETE /api/points-arret/{id}` | Conducteur propriétaire. Un déplacement exige le même propriétaire sur les deux trajets | `200`, `201` ou `204` |
| `GET /api/reservations`, `GET /api/reservations/{id}` | Passager sur ses réservations. Conducteur sur les réservations de ses trajets | `200` |
| `POST /api/reservations`, `PATCH /api/reservations/{id}/annuler` | Passager sur ses réservations | `201` ou `204` |
| `PUT, DELETE /api/reservations/{id}` | Interdits aux deux rôles | `403` |

### Exemples JSON

Voici le corps de login et la réponse `200`.

```json
{"email":"driver.a@brief.test","password":"<mot-de-passe-local>"}
```

```json
{"accessToken":"<jwt>","refreshToken":"<token-opaque>","tokenType":"Bearer"}
```

Le refresh et le logout acceptent le même corps.

```json
{"refreshToken":"<token-opaque>"}
```

Une recherche de profils renvoie un tableau de résumés.

```json
[{"id":1,"nom":"Brief","prenom":"Amina"}]
```

Corps de création d’un conducteur, d’un véhicule, d’un trajet, puis d’une réservation. Pour créer un passager, utilisez le corps profil sans `numeroPermis`.

```json
{"nom":"Brief","prenom":"Amina","email":"driver.a@brief.test","telephone":"0600000001","numeroPermis":"BRIEF-A"}
```

```json
{"conducteurId":1,"marque":"Dacia","modele":"Logan","immatriculation":"BRIEF-A","couleur":"Blanc","capacite":4}
```

```json
{
  "conducteurId": 1,
  "vehiculeId": 1,
  "villeDepart": "Rabat",
  "villeArrivee": "Casablanca",
  "dateDepart": "2035-01-01T10:00:00",
  "placesProposees": 4,
  "pointsArret": [
    {"ville":"Rabat","ordre":0,"heurePassage":"2035-01-01T10:00:00","prixDepuisDepart":0},
    {"ville":"Casablanca","ordre":1,"heurePassage":"2035-01-01T12:00:00","prixDepuisDepart":80}
  ]
}
```

```json
{"passagerId":2,"trajetId":3,"pointMonteeId":5,"pointDescenteId":6,"nombrePlaces":1}
```

Exemples de réponses `401` et `403` avec les cinq champs.

```json
{"timestamp":"2026-12-13T10:30:00","code":401,"type":"UNAUTHORIZED","message":"Authentification requise.","chemin":"/api/trajets"}
```

```json
{"timestamp":"2026-12-13T10:30:00","code":403,"type":"FORBIDDEN","message":"Accès interdit.","chemin":"/api/reservations/42"}
```

## Authentification JWT

HTTP Basic envoie les identifiants encodés en Base64 à chaque requête et s’appuie sur TLS pour protéger le transport. Ici, le client échange les identifiants une fois au login et réutilise un JWT Bearer de 15 minutes. L’API désactive HTTP Basic, Form Login et les sessions serveur. Utilisez TLS hors du poste local.

Le JWT comporte `header.payload.signature`. Le payload lisible contient notamment `sub` (ID du compte), `role`, `iat`, `exp` et `jti`. `JwtAuthenticationFilter` est placé avant `UsernamePasswordAuthenticationFilter`. Il valide la signature et la durée, vérifie l’état du compte en base et utilise son rôle actuel. Le refresh token est aléatoire, expire après sept jours et seule son empreinte SHA-256 est stockée dans `refresh_tokens`.

```mermaid
sequenceDiagram
    participant C as Client
    participant A as API login
    participant DB as PostgreSQL
    C->>A: Email et mot de passe
    A->>DB: Charger le compte et vérifier avec BCrypt
    A->>DB: Enregistrer l’empreinte du refresh token
    A-->>C: 200 Access Token et Refresh Token
```

```mermaid
sequenceDiagram
    participant C as Client
    participant F as JwtAuthenticationFilter
    participant S as Autorisation et service
    C->>F: Requête avec JWT Bearer
    F->>F: Vérifier signature, expiration et compte actif
    alt JWT valide
        F->>S: Identité et rôle courant
        S-->>C: Réponse métier ou 403 selon le rôle et le propriétaire
    else JWT absent, vide ou invalide
        F-->>C: 401 par la chaîne Spring Security
    end
```

```mermaid
sequenceDiagram
    participant C as Client
    participant A as API refresh
    participant DB as PostgreSQL
    C->>A: Refresh Token actuel
    A->>DB: Rechercher et verrouiller par empreinte
    alt Token actif
        A->>DB: Révoquer et enregistrer le remplaçant dans la même transaction
        A-->>C: 200 Deux nouveaux tokens
    else Token expiré, révoqué ou compte désactivé
        A-->>C: 401 JSON
    end
```

```mermaid
sequenceDiagram
    participant C as Client
    participant A as API logout
    participant DB as PostgreSQL
    C->>A: Refresh Token
    A->>DB: Révoquer le token connu
    A-->>C: 204
```

Le logout révoque le refresh token utilisé. Le JWT déjà émis reste valable jusqu’à son expiration tant que le compte est actif.

## Elasticsearch et Kibana

Ouvrez Kibana sur `http://localhost:5601` après avoir généré une requête applicative. Créez une Data View `covoiturage-logs-*` avec `@timestamp` comme champ temporel. Dans Discover, choisissez la période du test puis essayez ces requêtes KQL.

| Usage | Requête |
|---|---|
| Refus d’authentification et d’autorisation | `event: "security_denied" and httpStatus: ("401" or "403")` |
| Historique de la réservation 42, y compris annulation liée au trajet | `businessId: "42" and event: (reservation_created or reservation_cancelled or reservation_cancelled_by_trip)` |
| Conflits et raisons journalisées | `event: "http_conflict" and httpStatus: "409" and conflictReason: *` |

Affichez les colonnes `@timestamp`, `level`, `environment`, `user`, `role`, `endpoint`, `httpStatus`, `businessId`, `trajetId` et `conflictReason` selon le cas. `user` est un ID de compte vérifié ou `anonymous`, `endpoint` est un modèle de route, et `conflictReason` est un code stable comme `duplicate_reservation` ou `concurrent_update`. Les événements métier sont émis après validation de la transaction. La configuration de test garde les journaux JSON en console.

## Modèle de données

[Diagramme de classes](diagramedeClass.png) · [Source PlantUML](docs/diagramedeClass.puml)

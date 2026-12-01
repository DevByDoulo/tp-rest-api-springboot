# TP – API REST sécurisée avec Spring Boot (produits et utilisateurs)

API JSON de gestion de **produits** et d'**utilisateurs**, persistée dans **PostgreSQL**, protégée par
**JWT HS256** avec deux rôles (`USER`, `ADMIN`) et documentée avec **Swagger UI**.

## 1. Versions

| Composant | Version | Où elle est fixée |
|---|---|---|
| Java | 21 minimum (testé avec Temurin 25) | `pom.xml` : `java.version`, règle `maven-enforcer` |
| Spring Boot | 3.5.16 | `pom.xml` : parent |
| Maven | 3.9.x (testé avec 3.9.16) | `pom.xml` : règle `requireMavenVersion` |
| Spring Web | Spring MVC 6.2.x (géré par Boot) | `spring-boot-starter-web` |
| Sécurité | Spring Security 6.5.x (géré par Boot) | `spring-boot-starter-security` |
| JPA | Spring Data JPA 3.5.x / Hibernate 6.6.x | `spring-boot-starter-data-jpa` |
| Validation | Hibernate Validator 8.0.x | `spring-boot-starter-validation` |
| PostgreSQL | serveur 16 (≥ 15) ; driver JDBC 42.7.x géré par Boot | `org.postgresql:postgresql` |
| JWT | JJWT 0.12.6 | `pom.xml` : `jjwt.version` |
| Documentation (Swagger) | springdoc-openapi 2.8.8 | `pom.xml` : `springdoc.version` |

Vérifier que Maven utilise le bon JDK : `mvn -v` doit afficher `Java version: 21` ou plus (sinon corriger `JAVA_HOME`).
La règle *enforcer* fait échouer le build sinon.

## 2. Organisation

```
src/main/java/sn/isep/tprest
├── entity/        User, Product, Role (mappings JPA)
├── dto/           Requêtes/réponses (jamais d'entité JPA exposée), ApiError
├── repository/    Accès aux données (Spring Data JPA)
├── service/       Règles métier : UserService, ProductService, AuthService
├── controller/    AuthController, ProductController, UserController (HTTP uniquement)
├── security/      JwtService, JwtAuthenticationFilter, gestion 401/403 en JSON
├── exception/     GlobalExceptionHandler, exceptions métier
├── validation/    Normalisation, contraintes @ValidPassword, @MaxTwoDecimals…
├── config/        SecurityConfig, OpenApiConfig
└── bootstrap/     BootstrapAdminRunner (profil bootstrap)
```

### URI

| Méthode | Chemin | Fonction | Accès | Succès |
|---|---|---|---|---|
| POST | `/api/auth/register` | Inscrire un compte USER | Public | 201 |
| POST | `/api/auth/login` | Authentifier et émettre un JWT | Public | 200 |
| GET | `/api/products` | Lister les produits | USER ou ADMIN | 200 |
| GET | `/api/products/{id}` | Consulter un produit | USER ou ADMIN | 200 |
| POST | `/api/products` | Créer un produit | ADMIN | 201 |
| PUT | `/api/products/{id}` | Modifier un produit | ADMIN | 200 |
| DELETE | `/api/products/{id}` | Supprimer un produit | ADMIN | 204 |
| GET | `/api/users` | Lister les utilisateurs | ADMIN | 200 |
| GET | `/api/users/{id}` | Consulter un utilisateur | ADMIN | 200 |
| POST | `/api/users` | Créer un utilisateur et son rôle | ADMIN | 201 |
| PUT | `/api/users/{id}` | Modifier un utilisateur | ADMIN | 200 |
| DELETE | `/api/users/{id}` | Supprimer un utilisateur | ADMIN | 204 |

`/api/users/{id}` reste réservé à ADMIN, même lorsqu'un USER veut consulter son propre compte (403).
Une création renvoie le DTO et un en-tête `Location`. Une suppression renvoie 204 sans corps.

## 3. Préparer PostgreSQL (base vierge)

Les commandes utilisent le port **5432** ; adaptez-le (`-p`) si votre serveur écoute ailleurs (ex. 5433).

### 3.1 Variables d'environnement

| Variable | Exemple documentaire (sans secret réel) | Usage |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/tp_rest` | URL JDBC → `spring.datasource.url` |
| `DB_USERNAME` | `tp_api` | → `spring.datasource.username` |
| `DB_PASSWORD` | `<mot_de_passe_local_a_definir>` | → `spring.datasource.password` |
| `JWT_SECRET_BASE64` | `<cle_base64_generee_localement>` | Clé de signature JWT |
| `JWT_TTL_SECONDS` | `900` | Validité de 15 minutes |
| `SPRING_PROFILES_ACTIVE` | `tp` | Profil d'exécution du TP |
| `TEST_DB_URL` / `TEST_DB_USERNAME` / `TEST_DB_PASSWORD` | `jdbc:postgresql://localhost:5432/tp_rest_test`, `tp_api`, `<…>` | Base **séparée** des tests |

1. Copier l'exemple : `Copy-Item .env.example .env` (le fichier `.env` est exclu de Git).
2. Choisir localement un mot de passe pour `tp_api` et le placer dans `DB_PASSWORD` et `TEST_DB_PASSWORD`.
3. Générer la clé JWT (voir §6) et la placer dans `JWT_SECRET_BASE64`.
4. Charger le fichier dans le terminal. **Spring Boot ne lit pas `.env`** : il lit les variables d'environnement
   du processus, d'où ce chargement explicite :
   - PowerShell : `. .\scripts\load-env.ps1` (point + espace : exécution dans la session courante)
   - bash : `set -a; source .env; set +a`

Aucun mot de passe ni clé de secours n'est codé en dur : si `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
ou `JWT_SECRET_BASE64` manque, **l'application refuse de démarrer** (placeholder non résolu) ; une clé JWT
de moins de 32 octets après décodage est également refusée au démarrage.

### 3.2 Création de la base et du rôle (compte d'administration)

Avec le compte d'administration PostgreSQL (`postgres`), une seule fois :

```powershell
. .\scripts\load-env.ps1
psql -h localhost -p 5432 -U postgres -d postgres -v "api_password=$env:DB_PASSWORD" -f sql/01-create-database-and-role.sql
```

ou, équivalent : `.\scripts\create-database.ps1 -Port 5432 -AdminUser postgres`.

Le script [sql/01-create-database-and-role.sql](sql/01-create-database-and-role.sql) (rejouable) exécute en substance :

```sql
CREATE ROLE tp_api LOGIN PASSWORD '<mot_de_passe_local_a_definir>'
       NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS;
CREATE DATABASE tp_rest      OWNER tp_api ENCODING 'UTF8' TEMPLATE template0;
CREATE DATABASE tp_rest_test OWNER tp_api ENCODING 'UTF8' TEMPLATE template0;
-- dans chaque base : schéma public
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
ALTER SCHEMA public OWNER TO tp_api;
GRANT USAGE, CREATE ON SCHEMA public TO tp_api;
```

`tp_api` est propriétaire des bases et du schéma `public`, peut y créer et utiliser ses tables, mais n'est
ni superutilisateur ni autorisé à créer d'autres bases ou rôles. **Spring Boot se connecte uniquement avec `tp_api`.**

### 3.3 Pourquoi `ddl-auto=update` dans le profil `tp`

- `update` crée les tables/colonnes manquantes au démarrage **sans jamais supprimer** les tables existantes :
  les données sont conservées d'un démarrage à l'autre.
- `create` supprime puis recrée le schéma à chaque démarrage, `create-drop` le supprime aussi à l'arrêt :
  les données seraient perdues.
- `update` ne remplace pas des migrations : il n'ajoute pas toujours une contrainte à une table existante et ne
  corrige pas une contrainte déjà présente. Le script reproductible
  [sql/02-complements-schema.sql](sql/02-complements-schema.sql) (à lancer avec `tp_api` après le premier
  démarrage) garantit les contraintes attendues et affiche le schéma obtenu :
  `psql -h localhost -p 5432 -U tp_api -d tp_rest -f sql/02-complements-schema.sql`
- Hors profil `tp`, `ddl-auto=none` : aucune modification automatique du schéma. Les migrations de production
  ne sont pas traitées dans ce TP.

Schéma obtenu :

| Table | Colonne | Type | Contraintes |
|---|---|---|---|
| users | id | bigint identity | PK |
| users | name | varchar(100) | not null |
| users | email | varchar(254) | not null, `uk_users_email` UNIQUE, `ck_users_email_lowercase` |
| users | password_hash | varchar(72) | not null (BCrypt) |
| users | role | varchar(10) | not null, `'USER'`/`'ADMIN'` (libellé, pas l'ordinal) |
| products | id | bigint identity | PK |
| products | name | varchar(100) | not null |
| products | description | varchar(1000) | nullable |
| products | price | numeric(12,2) | not null, `ck_products_price_positive` (> 0) |

## 4. Démarrer

```powershell
. .\scripts\load-env.ps1          # DB_*, JWT_*, SPRING_PROFILES_ACTIVE=tp
mvn spring-boot:run
```

ou `mvn -DskipTests package` puis `java -jar target/tp-rest-api-1.0.0.jar`.

Swagger UI : **http://localhost:8080/swagger-ui/index.html** (`/swagger-ui.html` y redirige).
Document OpenAPI : http://localhost:8080/v3/api-docs (et `/v3/api-docs.yaml`).

Persistance : créer un produit, arrêter l'application (Ctrl+C), la redémarrer : le produit est toujours listé.

## 5. Comptes : premier ADMIN, désactivation du bootstrap, USER de test

### 5.1 Premier ADMIN (profil `bootstrap`)

Le profil `bootstrap` est désactivé par défaut. On l'active **une seule fois**, sur **une seule instance**,
en complément de `tp`, avec trois variables **temporaires** définies dans le terminal (pas dans `.env`) :

```powershell
. .\scripts\load-env.ps1
$env:SPRING_PROFILES_ACTIVE = "tp,bootstrap"
$env:BOOTSTRAP_ADMIN_NAME = "Admin TP"
$env:BOOTSTRAP_ADMIN_EMAIL = "admin.tp@example.com"
$env:BOOTSTRAP_ADMIN_PASSWORD = Read-Host "Mot de passe ADMIN (8 a 72 caracteres)"
mvn spring-boot:run
```

Règles appliquées (mêmes validations et même hachage BCrypt que les autres créations) :
- aucun ADMIN : le compte est créé (journal : `premier ADMIN créé (id=…, email=…)`, sans mot de passe) ;
- un ADMIN existe déjà : **aucun compte n'est modifié** ;
- aucun ADMIN mais email déjà pris : l'application **s'arrête** avec un message explicite, sans promouvoir le
  compte existant ni changer son mot de passe ;
- valeurs invalides : arrêt avec la liste des champs refusés (jamais la valeur du mot de passe).
Un verrou consultatif PostgreSQL protège contre deux lancements simultanés. Aucun endpoint public
d'initialisation ni mot de passe par défaut n'existe.

### 5.2 Désactiver le bootstrap

Après le message de réussite : arrêter l'application (Ctrl+C), retirer le profil et les variables, redémarrer en `tp` seul :

```powershell
Remove-Item Env:BOOTSTRAP_ADMIN_NAME, Env:BOOTSTRAP_ADMIN_EMAIL, Env:BOOTSTRAP_ADMIN_PASSWORD
$env:SPRING_PROFILES_ACTIVE = "tp"
mvn spring-boot:run
```

### 5.3 USER de test

Par l'inscription publique (Swagger : `POST /api/auth/register`, ou en ligne de commande) :

```powershell
$pwd_user = Read-Host "Mot de passe USER (8 a 72 caracteres)"
$body = @{ name = "Awa Diop"; email = "awa.diop@example.com"; password = $pwd_user } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/auth/register -ContentType "application/json" -Body $body
```

Réponse attendue : `201` avec `"role":"USER"`. Les mots de passe sont choisis localement, jamais versionnés.

## 6. JWT et choix de sécurité

**Génération de la clé** (32 octets aléatoires, encodés en Base64, taille vérifiée après décodage) :

```powershell
.\scripts\generate-jwt-secret.ps1
```

(bash : `openssl rand -base64 32`). Une phrase ou 32 caractères choisis à la main ne conviennent pas ;
l'application refuse au démarrage une clé de moins de 32 octets décodés.

- **Durée** : `JWT_TTL_SECONDS` (900 s = 15 min dans le profil `tp`). La réponse de connexion contient
  `accessToken`, `tokenType: "Bearer"`, `expiresIn: 900`.
- **Contenu** : `sub` = id stable de l'utilisateur, `iat`, `exp`. Aucun mot de passe, hachage ni rôle.
- **Vérification** à chaque requête : signature, algorithme **HS256 uniquement**, expiration ; les tokens non
  signés (`alg: none`), modifiés, mal formés ou expirés sont refusés (401 JSON).
- Le compte est **rechargé en base** à chaque requête : compte supprimé → 401 ; rôle modifié → appliqué dès la
  requête suivante (`USER` → `ROLE_USER`, `ADMIN` → `ROLE_ADMIN`, utilisés par `hasRole`).
- **Sans état** : `SessionCreationPolicy.STATELESS`, pas de formulaire, pas de HTTP Basic, aucun cookie.
- **CSRF désactivé** : l'attaque CSRF exploite un identifiant que le navigateur joint automatiquement (cookie).
  Ici le JWT n'est transmis que dans l'en-tête `Authorization`, qu'un site tiers ne peut pas faire ajouter ;
  la protection CSRF n'apporte donc rien.
- **Mots de passe** : 8 à 72 caractères Unicode, conservés tels quels, hachés avec BCrypt à chaque création ou
  changement (jamais re-hachés). BCrypt n'utilisant que 72 **octets**, un mot de passe de ≤ 72 caractères dont
  l'UTF‑8 dépasse 72 octets (accents nombreux, emojis) est refusé en 400 plutôt que tronqué silencieusement.
- **Connexion** : email inconnu et mauvais mot de passe → même message générique en 401.
- **Limites retenues (hors périmètre)** : pas de renouvellement (refresh token) ni de révocation. Un token déjà
  émis reste valide jusqu'à son expiration (15 min max), y compris après un changement de mot de passe ; en
  revanche l'existence du compte et son rôle actuel sont contrôlés à chaque requête.
- Swagger : seules `/swagger-ui.html`, `/swagger-ui/**`, `/v3/api-docs`, `/v3/api-docs/**`,
  `/v3/api-docs.yaml` sont publiques ; les routes métier gardent leurs règles.

## 7. Erreurs

Format commun (API, conversions et Spring Security) :

```json
{"status":400,"message":"Données invalides","errors":{"price":"Le prix doit être strictement positif"},"path":"/api/products","timestamp":"..."}
```

| Statut | Situation |
|---|---|
| 400 | Donnée invalide, champ non autorisé (ex. `role` à l'inscription, `id` dans un corps), rôle inconnu, identifiant mal formé, JSON illisible |
| 401 | Connexion incorrecte ; token absent, invalide ou expiré ; compte supprimé |
| 403 | Rôle insuffisant |
| 404 | Produit ou utilisateur inexistant (appelant autorisé) |
| 409 | Email normalisé déjà utilisé (inscription, création, modification) |

Aucune réponse ne contient de mot de passe, hachage, token, détail SQL ou trace. Seule la violation de la
contrainte `uk_users_email` devient un 409 ; les autres erreurs de base restent des 500 génériques.

## 8. Tests

Les tests d'intégration utilisent la configuration de sécurité réelle et **PostgreSQL** sur la base
**`tp_rest_test`**, séparée de la démonstration (schéma recréé à chaque exécution). La clé JWT de test est
générée aléatoirement à chaque exécution.

```powershell
. .\scripts\load-env.ps1      # définit TEST_DB_URL, TEST_DB_USERNAME, TEST_DB_PASSWORD
mvn test
```

| Classe | Contenu |
|---|---|
| `unit/JwtServiceTest` | contenu du JWT, expiration (horloge contrôlée), tokens non signés/altérés/autre clé/HS512, clé trop courte |
| `unit/DtoValidationTest` | normalisation, longueur Unicode du mot de passe, 1.230 refusé, absent vs null sur PUT |
| `unit/UserServiceTest` | rôle USER à l'inscription, BCrypt, hachage conservé, 409, 404 |
| `unit/BootstrapAdminRunnerTest` | règles du premier ADMIN |
| `integration/AuthSecurityIntegrationTest` | inscription, connexion, tokens absents/invalides/expirés, 401/403, compte supprimé, changement de rôle et de mot de passe, absence de session, documentation publique |
| `integration/ProductIntegrationTest` | CRUD, droits USER/ADMIN, 404/400, tableau de validation sur POST et PUT, prix exact |
| `integration/UserIntegrationTest` | CRUD, tableau de validation sur POST et PUT, 409 après normalisation, conservation de son email, hachage conservé |
| `integration/PostgresPersistenceIntegrationTest` | doublon d'email refusé par PostgreSQL en contournant le service, contraintes, mapping |

## 9. Démonstration Swagger UI (10 min)

1. Ouvrir http://localhost:8080/swagger-ui/index.html sans token ; `POST /api/auth/register` → 201, `role: USER`.
2. `POST /api/auth/login` avec ce compte ; copier `accessToken`.
3. **Authorize** → coller le JWT seul (sans guillemets ni `Bearer`) → Authorize → Close.
4. `GET /api/products` → 200 ; `POST /api/products` → 403 ; `GET /api/users` → 403.
5. **Logout** dans Authorize, se connecter avec l'ADMIN, coller son token. Produit : POST (201) → GET → PUT → DELETE (204).
   Utilisateur : POST (201) → GET → PUT → DELETE (204).
6. Logout : `GET /api/products` → 401. Avec l'ADMIN : un POST produit avec `"price": 1.230` → 400 ;
   un POST utilisateur avec l'email d'un compte existant → 409.

Dans la commande *curl* générée par Swagger, vérifier un seul en-tête `Authorization: Bearer <token>`.
Masquer token et mots de passe dans les captures ; ne pas remettre d'export réseau brut.

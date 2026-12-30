# Pharmacie et ordonnances électroniques

Application distribuée de gestion des ordonnances et de leur délivrance, conforme au cahier des charges.

## Architecture

Le client React passe par `api-gateway`. Les services métier Spring Boot communiquent en HTTP/JSON, à l'exception de `delivrance-service` qui consomme le contrat SOAP fixe de `assurance-service`. Le service de délivrance orchestre la saga et publie les événements RabbitMQ consommés par `notification-service`.

Chaque service métier possède sa base PostgreSQL dédiée. Les identifiants et rôles sont émis par `patient-service` sous forme de JWT. Le diagramme initial est dans [`docs/architecture.puml`](docs/architecture.puml).

## Structure du dépôt

```text
services/
  api-gateway/
  patient-service/
  medicament-service/
  ordonnance-service/
  stock-service/
  assurance-service/
  delivrance-service/
  notification-service/
frontend/
docs/
```

## Démarrage

Prérequis : Docker et Docker Compose. Pour créer une configuration locale, copiez l'exemple puis démarrez depuis la racine :

```powershell
Copy-Item .env.example .env
docker compose up --build
```

Le fichier `.env.example` fournit les réglages de démonstration locaux. `.env` reste ignoré par Git. La gateway utilise le port hôte `8080` par défaut. Si ce port est déjà occupé, définissez `GATEWAY_PORT=8088` et `VITE_API_URL=http://localhost:8088` dans votre `.env`, puis reconstruisez la stack (`docker compose up --build -d`).

Seuls la gateway (`8080`, ou `GATEWAY_PORT`) et le frontend (`3000`) sont publiés par défaut. Pour le débogage local avec les ports directs des services, bases et SOAP, le fichier optionnel `docker-compose.dev.yml` ajoute ces ports :

```sh
docker compose -f docker-compose.yml -f docker-compose.dev.yml up
```

Services actuellement démarrés par Compose :

- `api-gateway` point d'entrée REST sur `http://localhost:8080`.
- `frontend` interface React sur `http://localhost:3000`.
- Les services REST, SOAP, bases et RabbitMQ ne publient pas de port hôte par défaut; utilisez la gateway. Leurs ports directs sont disponibles avec le Compose de développement ci-dessus (`assurance-service` SOAP sur `http://localhost:8081/ws`).

Comptes patient de démonstration (mot de passe identique au nom de rôle en minuscules) : `medecin@ordolink.tn`, `pharmacien@ordolink.tn`, `patient@ordolink.tn`. Le patient utilise `ASSURE-DEMO-001`. L'API patient expose `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `GET /api/v1/patients/{id}`, `GET /api/v1/patients/lookup?email=...` et la recherche par préfixe email `GET /api/v1/patients/search?q=...` (JWT MEDECIN). Les mots de passe sont stockés avec BCrypt et les connexions renvoient un JWT HS256. En déploiement, définir une `JWT_SECRET` d'au moins 32 octets.

Le catalogue médicament offre `GET /api/v1/medicaments?q=&page=0&size=20`, `GET /api/v1/medicaments/{id}`, `POST /api/v1/medicaments` (JWT requis, rôle `PHARMACIEN`) et `GET /api/v1/medicaments/interactions?ids=id1,id2`. Vingt médicaments de démonstration sont préchargés. Le service ordonnance expose `POST /api/v1/ordonnances` (JWT `MEDECIN`, corps `patientId`, `dateExpiration` au format `YYYY-MM-DD`, `lignes: [{medicamentId, quantite}]`), `GET /api/v1/ordonnances/{id}`, `GET /api/v1/ordonnances?patientId=...`, `GET /api/v1/ordonnances/search?q=...` (préfixe UUID, rôle MEDECIN ou PHARMACIEN) et `POST /api/v1/ordonnances/{id}/deliver`. Une interaction connue entre lignes bloque la création; la livraison est idempotente et refuse les ordonnances expirées.

Le service delivrance expose `POST /api/v1/delivrances` (JWT `PHARMACIEN`, corps `{ordonnanceId, pharmacieId}`) et `GET /api/v1/delivrances/{id}`. Il réserve le stock, appelle les trois opérations SOAP d'assurance, confirme ou compense le stock, puis marque l'ordonnance comme délivrée. Les délivrances confirmées publient `delivrance.confirmee` dans `ordolink.events`. Pour le scénario nominal, initialiser le stock avant de délivrer; dans la vue pharmacien, rechercher l'ordonnance puis cliquer sur `Préparer le stock démo` si nécessaire. Le paramètre de démonstration `SAGA_FAIL_AT` accepte `STOCK`, `ASSURANCE`, `CONFIRM`, `ORDONNANCE` ou une valeur vide; définir la variable puis recréer le service avec `docker compose up --build -d delivrance-service`. Créer une ordonnance neuve pour chaque scénario, car une délivrance existante est idempotente et renvoyée telle quelle. Les échecs aux trois premières étapes renvoient `ANNULEE`; un échec persistant de mise à jour ordonnance après trois essais renvoie `A_TRAITER_MANUELLEMENT` et déclenche une compensation.

Le service assurance contient un compte de démonstration `ASSURE-DEMO-001` (couverture active, taux 70 %). Le service de stock expose :

- `POST /inventory` et `GET /inventory/{pharmacyId}/{medicationId}` ;
- `POST /reservations` avec `pharmacyId`, `medicationId`, `quantity` ;
- `POST /reservations/{id}/confirm` et `POST /reservations/{id}/release`.
- `POST /reservations/{id}/compensate-confirm` pour la compensation interne d'une réservation déjà confirmée par la saga.

Le service notification consomme la file durable `notification.delivrance.confirmee` liée à `ordolink.events` / `delivrance.confirmee`, journalise une simulation d'email et de SMS et garde les 100 dernières notifications en mémoire. `GET /api/v1/notifications` permet de les consulter; la liste est réinitialisée au redémarrage. L'API Gateway expose les routes REST sur le port 8080, valide les JWT HS256 avec le même `JWT_SECRET`, autorise publiquement `/api/v1/auth/**`, et transmet `X-User-Id` / `X-User-Role`. Il protège la création d'ordonnance pour MEDECIN, la délivrance et les écritures stock pour PHARMACIEN, ainsi que la lecture des ordonnances propres au PATIENT. Le frontend sur le port 3000 propose les trois vues médecin, pharmacien et patient et appelle uniquement la gateway.

Les appels SOAP de démonstration sont dans [`docs/soap-curl.md`](docs/soap-curl.md), les scénarios HTTP dans [`docs/postman/ordolink.postman_collection.json`](docs/postman/ordolink.postman_collection.json), et les diagrammes dans `docs/`. Le déploiement d'une VM est décrit dans [`docs/deploy.md`](docs/deploy.md). Les tests unitaires de saga se lancent avec `mvn -f services/delivrance-service/pom.xml test`.

## Flux de délivrance

1. Vérifier l'ordonnance et créer une délivrance en attente.
2. Réserver le stock de la pharmacie.
3. Vérifier la couverture et calculer le remboursement auprès du service SOAP.
4. Confirmer le stock. En cas d'échec, annuler le remboursement puis libérer la réservation.
5. Marquer l'ordonnance comme délivrée.
6. Confirmer la délivrance et publier `DelivranceConfirmee` pour les notifications.

Les opérations de compensation et l'idempotence par ordonnance sont des invariants de la saga.

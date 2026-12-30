# Déploiement sur une VM

Utilisez une VM Linux unique (par exemple EC2) avec Docker Engine et le plugin Docker Compose. Clonez le dépôt sur la VM, puis créez `.env` à la racine :

```dotenv
JWT_SECRET=replace-with-at-least-32-random-bytes
SAGA_FAIL_AT=
VITE_API_URL=http://VM_PUBLIC_DNS:8080
```

Construisez et lancez toute la stack :

```sh
docker compose up --build
docker compose ps
```

Le Compose normal publie uniquement le frontend sur `3000/tcp` et la gateway sur `8080/tcp` (ou la valeur `GATEWAY_PORT`). Ouvrez ces deux ports puis visitez `http://VM_PUBLIC_DNS:3000`. Les ports directs des services, SOAP, bases et RabbitMQ sont réservés au débogage local; le fichier optionnel `docker-compose.dev.yml` les publie et s'utilise avec :

```sh
docker compose -f docker-compose.yml -f docker-compose.dev.yml up
```

N'utilisez pas cet override sur une VM exposée. Pour un déploiement public, placez un reverse proxy HTTPS devant les deux ports publics et configurez `VITE_API_URL` sur l'URL HTTPS de la gateway avant le build.

Les volumes Compose conservent les bases entre redémarrages. Gardez `.env` hors du contrôle de version et remplacez les mots de passe de démonstration avant d'utiliser des données réelles. `SAGA_FAIL_AT` doit rester vide en fonctionnement normal; changer cette valeur puis recréer `delivrance-service` active le scénario de compensation correspondant.

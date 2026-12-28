# Démarrer le projet Démat DGSI

## Ce qu'il faut
- Docker Desktop, ouvert, avec environ 4 Go de mémoire libre.
- Internet pour le premier lancement (Docker télécharge plusieurs centaines de Mo, dont LibreOffice).
- Rien d'autre à installer : ni Java, ni Node, ni PostgreSQL.
- Les ports 4200, 8080, 8081, 8025, 1025 et 5432 libres.

## Lancer
Dans un terminal, depuis ce dossier :

1. Copier `.env.example` en `.env`, puis y choisir ses propres mots de passe.
   - Windows (PowerShell) : `Copy-Item .env.example .env`
   - Mac ou Linux : `cp .env.example .env`
2. Lancer `docker compose up -d --build` (plusieurs minutes la première fois).
3. Attendre environ une minute après la fin de la commande, puis ouvrir http://localhost:4200

Les scripts de la base (`backend/src/main/resources/db/migration`) s'exécutent tout seuls au premier démarrage.
L'adresse fonctionne seulement sur la machine où le projet est lancé.

Les mails de test arrivent sur http://localhost:8025.

## Comptes de test
Mot de passe pour tous : `Test1234!`. Ces comptes sont réservés aux essais en local.

| Compte | Rôle |
|---|---|
| `superadmin` | Gère les organisations et nomme leurs administrateurs |
| `admin` | Une fois nommé, administre son organisation |
| `manager` | Une fois nommé, configure et publie ses procédures |
| `agent` | Traite les dossiers des opérations confiées |
| `citoyen` | Dépose et suit ses demandes |

## Première utilisation
La base est presque vide : il faut donner les rôles une fois.

1. Se connecter une fois avec `admin`, `manager` et `agent` : une personne apparaît dans la liste après sa première connexion.
2. `superadmin` : créer une organisation, puis, dans « Utilisateurs », nommer `admin` administrateur et `manager` et `agent` agents simples.
3. `admin` : ouvrir la fiche de `manager`, lui donner le rôle « Manager de procédure », puis créer une procédure et le choisir.
4. `manager` : ajouter les opérations et les champs, associer `agent`, puis publier.
5. `admin` ou `manager` : dans « Modèles de documents », charger un modèle Word et le relier à la procédure. Des exemples sont dans `modeles-exemple`.
6. `citoyen` : déposer une demande. Quand la dernière opération est validée, il télécharge son acte.

## À savoir
- « Awa Traoré » apparaît deux fois : une personne d'exemple existe déjà dans la base. En cas de doute, associer les deux à l'opération.
- Le service `keycloak-init` peut s'arrêter avec « Connection refused » : ce n'est pas bloquant.
- Administration de Keycloak : http://localhost:8081/admin, compte `admin`, avec le mot de passe `KC_ADMIN_PASSWORD` du fichier `.env`.
- Pour un nouvel agent : créer son compte dans le realm `demat`, lui donner le rôle `ROLE_AGENT`, puis le faire se connecter une fois.

## Si ça ne démarre pas
- « port is already allocated » : un autre programme utilise le port (souvent un PostgreSQL sur 5432). L'arrêter, puis relancer.
- « Cannot connect to the Docker daemon » : Docker Desktop n'est pas ouvert.
- Voir l'état : `docker compose ps`. Voir les erreurs du serveur : `docker compose logs backend`.

## Arrêter et relancer
- `docker compose up -d` relance. Après une modification du code : `docker compose up -d --build`.
- `docker compose stop` arrête tout et garde les données.
- `docker compose down` supprime les conteneurs, mais garde les données et les comptes Keycloak.
- `docker compose down -v` efface tout : la base de l'application et les comptes Keycloak ajoutés à la main.
- Ne pas changer les `id` des comptes dans `keycloak/realm-demat.json` : l'application reconnaît chaque personne par cet identifiant.

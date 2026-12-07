# Lab — Spring Boot avec Docker

Travail de Mohamed Reda Boujir (`whosredais`). Projet Maven généré depuis Spring Initializr, avec Spring Boot 4.2.0, Java cible 17 et Spring Web MVC.

## API

| Route | Réponse |
| --- | --- |
| `/hello` | `Bonjour depuis Spring Boot!` |
| `/greet` | `Bonjour depuis Spring Boot!` par défaut ; utilise la variable `GREETING` lorsqu'elle est fournie |

## 1. Lancer en développement

Windows PowerShell :

```powershell
.\mvnw.cmd spring-boot:run
curl.exe http://localhost:8080/hello
```

Linux/macOS :

```sh
./mvnw spring-boot:run
curl http://localhost:8080/hello
```

Arrêter le processus avec Ctrl+C avant de démarrer une autre instance sur le même port.

## 2. Produire et vérifier le JAR

```powershell
.\mvnw.cmd clean package -DskipTests
java -jar target/demo-0.0.1-SNAPSHOT.jar
```

Le JAR contient le serveur Tomcat embarqué. Il peut être lancé sans IDE ni installation séparée de Tomcat. Le test de contexte généré par Initializr reste présent, mais `-DskipTests` ne l'exécute pas ; les vérifications du lab utilisent de vraies requêtes HTTP sur les services démarrés.

## 3. Image simple : JDK et JAR local

```sh
docker build -f Dockerfile.simple -t spring-boot-demo:1.0 .
docker run -d --name spring-demo -p 127.0.0.1:8080:8080 spring-boot-demo:1.0
curl http://localhost:8080/hello
docker logs spring-demo
docker stop spring-demo
docker rm spring-demo
```

Cette recette exige le JAR déjà produit dans `target/`. Le fichier **Dockerfile.simple.dockerignore** remplace le `.dockerignore` général pour cette construction et laisse passer uniquement le JAR nécessaire. Sans cette adaptation, ignorer `target/` empêcherait sa copie.

## 4. Variable d'environnement

```sh
docker run -d --name spring-demo -p 127.0.0.1:8080:8080 -e GREETING=Salut spring-boot-demo:1.0
curl http://localhost:8080/greet
docker logs -f spring-demo
```

Réponse : `Salut depuis Spring Boot!`. Quitter le suivi des logs avec Ctrl+C ne stoppe pas le conteneur.

```sh
docker stop spring-demo
docker rm spring-demo
```

Sans `-e GREETING=...`, `/greet` utilise `Bonjour`. `GREETING` est injectée au lancement : il n'est pas nécessaire de reconstruire l'image pour changer cette valeur.

## 5. Image optimisée : build multi-stage

```sh
docker build -t spring-boot-demo:2.0 .
docker run -d --name spring-demo -p 127.0.0.1:8080:8080 -e GREETING=Salut spring-boot-demo:2.0
curl http://localhost:8080/hello
curl http://localhost:8080/greet
docker exec spring-demo id -u
```

Le `Dockerfile` principal comporte deux étapes :

1. **builder** : image Maven avec JDK 17, téléchargement des dépendances, copie des sources et génération du JAR.
2. **runtime** : image JRE 17 Alpine, copie du seul JAR et exécution avec l'utilisateur non-root `10001`.

Le POM est copié avant les sources afin de réutiliser la préparation des dépendances lorsque seul le code change. Le cache BuildKit de `/root/.m2` accélère les résolutions Maven ; il n'entre pas dans l'image finale.

Le `.dockerignore` général retire notamment `target/`, Git, les fichiers d'IDE et les fichiers `.env`. Le build multi-stage produit son propre JAR dans le conteneur de construction ; il ne dépend pas du `target` de l'hôte.

```sh
docker stop spring-demo
docker rm spring-demo
```

## 6. Comparer les images et le cache

```sh
docker image inspect spring-boot-demo:1.0 spring-boot-demo:2.0 --format '{{.RepoTags}} {{.Size}}'
docker images --filter reference='spring-boot-demo*'
docker build --progress=plain -t spring-boot-demo:2.0 .
```

La seconde construction identique doit afficher des étapes `CACHED`. Les mesures réelles sont publiées dans `LAB-RESULTATS.json` et livrées avec les journaux dans l'archive du lab. Les tailles de l'énoncé (150 Mo / 32 Mo) sont des exemples, pas des résultats garantis. `docker image inspect .Size` mesure la taille logique de l'image, pas le volume compressé téléchargé ni l'espace disque supplémentaire après partage des couches.

Un JRE plus petit réduit les fichiers livrés ; cela ne garantit pas un gain de temps de démarrage. Les temps d'un seul essai ne constituent pas un benchmark.

Mesures réalisées sur les images finales Linux/amd64 :

| Image | Taille logique | Utilisateur |
| --- | ---: | --- |
| `spring-boot-demo:1.0` | 191,35 Mo | root |
| `spring-boot-demo:2.0` | 88,91 Mo | UID 10001 |

Réduction mesurée : environ **53,54 %**. Le premier build multi-stage a pris environ 169 s et le suivant environ 5 s dans l'environnement de test. L'image optimisée contient ici davantage de couches (8 contre 7), tout en étant beaucoup plus petite : le poids des fichiers compte davantage que le seul nombre de couches.

## 7. PostgreSQL facultatif, connexion réelle

L'API de base ne nécessite aucune base de données. Le profil Maven `postgres` ajoute le pilote PostgreSQL ; `DatabaseProbe`, désactivé par défaut, ouvre une connexion JDBC et exécute `SELECT 1` lorsque `LAB_DATABASE_ENABLED=true`.

Dans PowerShell, saisir un mot de passe local sans le mettre dans un fichier versionné :

```powershell
$secret = Read-Host 'Mot de passe PostgreSQL du lab' -AsSecureString
$env:POSTGRES_PASSWORD = [System.Net.NetworkCredential]::new('', $secret).Password
$env:GREETING = 'Salut'
docker compose -f compose.postgres.yml up -d --build --wait
curl.exe http://localhost:8080/greet
docker compose -f compose.postgres.yml logs spring-demo
docker compose -f compose.postgres.yml exec pg-demo psql -U lab -d mydb -c 'SELECT 1;'
```

Le log `PostgreSQL : SELECT 1 = 1, connexion JDBC validée` confirme la connexion depuis l'application, et pas seulement le démarrage du serveur PostgreSQL.

L'application utilise `jdbc:postgresql://pg-demo:5432/mydb`. `pg-demo` est le nom du service sur le réseau Docker `demo-net` ; il ne désigne pas le localhost du conteneur de l'API. Le port PostgreSQL n'est pas publié sur l'hôte. Le mot de passe n'est ni un argument de build ni une valeur incorporée à l'image.

Le projet Compose est propre à cet exercice (`spring-docker-lab`). Pour arrêter en conservant les données :

```sh
docker compose -f compose.postgres.yml down
```

Pour supprimer aussi les données de démonstration de ce projet, uniquement si elles sont devenues inutiles :

```sh
docker compose -f compose.postgres.yml down --volumes
```

Avec une base réellement hébergée, utiliser l'image `spring-boot-demo:postgres`, `LAB_DATABASE_ENABLED=true` et les valeurs `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` correspondant à cette base. Ce mode hébergé est documenté mais aucun serveur externe n'est contacté dans le lab.

## Adaptations de l'énoncé

- Spring Boot actuel exige Java 17 au minimum : Java 11 n'est donc pas retenu. Java 21 local peut compiler le code ciblant 17.
- Les deux recettes Docker sont conservées au lieu d'écraser la première. Les images officielles sont fixées par digest.
- Les ports sont publiés sur `127.0.0.1` pour le test local.
- Le runtime optimisé est non-root et ne contient ni Maven ni les sources.
- `EXPOSE` documente le port : seul `-p` le publie. Les instructions de métadonnées comme `EXPOSE` ne créent pas toutes une couche contenant des fichiers.
- La partie PostgreSQL ajoute effectivement le pilote et une vérification JDBC ; définir uniquement des variables ne suffit pas à prouver une connexion.
- Le nettoyage exécuté porte uniquement sur les conteneurs, réseau et volume créés par ce lab. Les autres services Docker restent intacts. Les images du lab sont conservées pour réutilisation et comparaison.
- La publication du code utilise le connecteur GitHub ; aucun `git push` natif ni publication d'image sur Docker Hub n'est prétendu réalisé.

## Références

- [Prérequis Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html)
- [Builds Docker multi-stage](https://docs.docker.com/build/building/multi-stage/)
- [Contexte et dockerignore](https://docs.docker.com/build/concepts/context/)
- [Données SQL avec Spring Boot](https://docs.spring.io/spring-boot/reference/data/sql.html)

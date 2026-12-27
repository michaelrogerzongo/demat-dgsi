# Règles du projet

À la fin de CHAQUE étape, sans que je le demande :
1. Lancer `mvn test` (ou `./mvnw test`).
2. Démarrer l'application avec `mvn spring-boot:run` en arrière-plan,
   attendre "Started", vérifier que Flyway n'a pas d'erreur, puis l'arrêter.
3. Si tout passe : `git status`, `git add .`, puis
   `git commit -m "Etape N : description"`.
4. Si quelque chose échoue : corriger. Après 3 essais, s'arrêter et expliquer.
5. Cocher l'étape dans PLAN.md et attendre ma validation.

Interdits : `git push`, `git reset --hard`, modifier une migration Flyway
déjà appliquée, supprimer ou désactiver un test, écrire un secret en dur,
commiter un fichier contenant un mot de passe.
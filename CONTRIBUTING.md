# Règles de travail en équipe

Ces règles servent à se répartir les tâches sans se marcher dessus, à garder `main` toujours fonctionnelle et à pouvoir retrouver qui a fait quoi au moment du rapport.

## 1. Prendre une tâche

1. Ouvrir [ROADMAP.md](ROADMAP.md) et choisir une tâche « À faire » dont les dépendances sont terminées.
2. Ouvrir l'issue correspondante (lien sur l'identifiant) et s'y assigner (`Assignees > assign yourself`).
3. Dans `ROADMAP.md`, inscrire son utilisateur GitHub dans la colonne Responsable et passer le statut à « En cours ». Cette modification seule peut être poussée directement sur `main` :

   ```sh
   git pull
   # modifier ROADMAP.md
   git commit -am "[CP1-04] Prise de la tâche"
   git push
   ```

4. Prévenir l'équipe sur le canal de discussion.

On ne reprend pas une tâche assignée à quelqu'un d'autre sans en avoir discuté avec cette personne. Si une tâche est trop grosse, la découper en sous-tâches (par exemple `CP1-06a`, `CP1-06b`) en créant de nouvelles issues avec le gabarit « Tâche » et en les ajoutant à la ROADMAP.

## 2. Branches

- `main` contient toujours une version qui compile et qui joue une partie complète. Personne ne pousse de code directement sur `main`.
- Une branche par tâche, nommée d'après son identifiant :

  ```sh
  git checkout main
  git pull
  git checkout -b cp1-04-generateur-deplacements
  ```

- Garder sa branche à jour avec `main` régulièrement :

  ```sh
  git fetch origin
  git merge origin/main
  ```

## 3. Commits

- Message au format `[ID] Description courte`, par exemple `[CP1-04] Ajout du blocage par les cases détruites`.
- Des commits petits et fréquents, chacun avec un but précis.
- Travail à deux sur le même poste : ajouter la ligne suivante à la fin du message de commit pour que GitHub crédite aussi la deuxième personne.

  ```
  Co-authored-by: Prénom Nom <adresse-courriel-github>
  ```

- Vérifier son identité Git une fois pour toutes, pour que les commits soient bien attribués :

  ```sh
  git config --global user.name "Prénom Nom"
  git config --global user.email "adresse-courriel-du-compte-github"
  ```

## 4. Pull requests

1. Pousser sa branche et ouvrir une pull request vers `main`. Le gabarit se remplit automatiquement.
2. Titre : `[ID] Description`. Dans la description : `Closes #numéro-de-l-issue`, pour que l'issue se ferme à la fusion.
3. Dans la même pull request, passer la tâche à « Terminé » dans `ROADMAP.md`.
4. Au moins un autre membre relit et approuve la pull request avant la fusion.
5. Avant de fusionner : le projet compile, les tests passent et une partie complète contre le serveur se déroule sans erreur.
6. Fusionner avec « Squash and merge », puis supprimer la branche.

## 5. Savoir qui a fait quoi

Plusieurs sources se complètent :

- La colonne Responsable de `ROADMAP.md`.
- Les issues fermées d'un membre : rechercher `is:issue is:closed assignee:UTILISATEUR` dans l'onglet Issues.
- L'historique Git : `git shortlog -sn` (nombre de commits par personne) ou l'onglet `Insights > Contributors` sur GitHub.
- Le journal des contributions à la fin de `ROADMAP.md`, pour le travail qui ne se voit pas dans le code (débogage en groupe, tests, recherche, rapport).

## 6. Code

- Code et commentaires en français, encodage UTF-8.
- Conventions Java habituelles : classes en `PascalCase`, méthodes et variables en `camelCase`, constantes en `MAJUSCULES`.
- Ne pas modifier `GameConnection.java` (fourni par le cours), sauf décision de l'équipe.
- Ne jamais coder en dur la taille du plateau, le temps par coup ou la couleur jouée : ces valeurs viennent du serveur.
- Ne pas versionner les fichiers générés (`out/`, `*.class`, `*.jar`) ni le serveur de jeu (`isolation-win11/`). Le fichier `.gitignore` s'en charge.

## 7. Versions remises

Pour chaque remise (point de contrôle 1, point de contrôle 2, tournoi) :

1. Vérifier que `main` est à jour et que toutes les tâches du jalon sont terminées.
2. Créer un tag : `git tag cp1` (ou `cp2`, `tournoi`) puis `git push origin cp1`.
3. Générer `Client-eq307.jar` à partir de ce tag (voir la section Compilation du README) et le tester avec `java -jar Client-eq307.jar`.
4. Créer une release GitHub sur ce tag et y joindre le `.jar` remis.

Ainsi, on sait toujours exactement quel code a été remis à chaque étape.

# LOG200 - Jeu Isolation

Agent intelligent pour une version modifiée du jeu Isolation, réalisé dans le cadre du laboratoire du cours LOG200 (Structures de données et algorithmes) à l'École de technologie supérieure, session d'automne 2026.

Le client Java se connecte au serveur de jeu fourni par le cours, reçoit l'état de la partie et choisit ses coups à l'aide de l'algorithme Minimax avec élagage alpha-bêta et d'une fonction d'évaluation heuristique.

L'énoncé complet se trouve dans [isolation.pdf](isolation.pdf).

## Équipe

Numéro d'équipe : **eq307**. Le fichier remis doit s'appeler `Client-eq307.jar`.

| Membre | Utilisateur GitHub |
|---|---|
| Amine Dahmane | [@DHMPROG](https://github.com/DHMPROG) |
| Eliott Demers-Gagné | [@PeetaBread](https://github.com/PeetaBread) |
| Mattias Gasparello | [@SillyBiIIy](https://github.com/SillyBiIIy) |

| Échéance | Date |
|---|---|
| Point de contrôle 1 | 11 novembre 2026 |
| Point de contrôle 2 | 25 novembre 2026 |
| Tournoi | 2 décembre 2026 |
| Remise du rapport | 7 décembre 2026 |

La répartition des tâches et le suivi de qui a fait quoi se trouvent dans [ROADMAP.md](ROADMAP.md). Les règles de travail en équipe (branches, commits, pull requests) sont décrites dans [CONTRIBUTING.md](CONTRIBUTING.md).

## Objectifs du laboratoire

- Implémenter l'algorithme Minimax et l'élagage alpha-bêta.
- Implémenter des heuristiques (fonctions d'évaluation) pour le jeu Isolation.
- Explorer et implémenter différentes stratégies pour améliorer l'efficacité de l'algorithme de décision.

Fonctions à implémenter au minimum :

1. **Générateur de mouvements** : produit tous les coups valides d'un joueur à partir de la configuration du plateau.
2. **Fonction d'évaluation** : attribue une valeur à une position et reconnaît correctement les positions gagnantes et perdantes.
3. **Algorithme alpha-bêta** : choisit le prochain coup en respectant le temps alloué par coup.

## Règles du jeu (version modifiée)

### Plateau

- Plateau de 12 x 12 cases. Colonnes `A` à `L` (de gauche à droite), rangées `1` à `12` (de bas en haut).
- Chaque joueur possède un pion. Selon l'exemple de message de l'énoncé, le pion rouge part de `G1` et le pion noir de `F12`. Le plateau initial étant transmis par le serveur, il ne faut pas coder ces positions en dur.
- Le joueur rouge joue en premier, puis les joueurs alternent.

### Déroulement d'un coup

Un coup se fait en deux étapes.

**1. Déplacement.** Le pion se déplace de 1 à 3 cases en ligne droite dans l'une des 8 directions (horizontale, verticale, diagonale). Une case détruite bloque le déplacement : le pion ne peut ni la traverser ni s'y arrêter.

**2. Destruction.** Le joueur choisit une case libre et la détruit pour le reste de la partie. Les cases admissibles dépendent du nombre de cases déjà détruites et de leur distance au pion adverse. D'après la figure 3 de l'énoncé, une case est « à distance d » du pion adverse lorsqu'elle se trouve à d cases de celui-ci en ligne droite dans l'une des 8 directions.

| Phase | Cases déjà détruites | Cases pouvant être détruites |
|---|---|---|
| 1 | moins de 10 | exactement 3 cases de l'adversaire ; sinon 2 cases ; sinon 1 case |
| 2 | de 10 à 19 | exactement 2 cases de l'adversaire ; sinon 1 case |
| 3 | 20 ou plus | 1 ou 2 cases de l'adversaire, au choix |

Le « sinon » signifie qu'on ne passe à la distance suivante que si aucune case valide n'existe à la distance précédente.

### Fin de partie

Le but est d'isoler l'adversaire. Le premier joueur qui ne peut plus déplacer son pion perd la partie.

### Contraintes imposées au programme

- Vérifier la validité du coup joué par l'adversaire.
- Respecter le temps alloué par coup : 5 secondes au tournoi, mais le programme doit fonctionner avec n'importe quelle limite (elle est transmise au début de chaque partie).
- Pouvoir jouer avec les rouges comme avec les noirs (la couleur est attribuée par le serveur).
- Jouer plusieurs parties consécutives sans être redémarré.
- S'exécuter avec la commande `java -jar Client-eq307.jar`. Toute non-conformité du nom ou de l'exécution peut coûter jusqu'à la totalité des points.

### Points à clarifier

Ces cas ne sont pas décrits explicitement dans l'énoncé. Ils sont à vérifier avec le serveur ou auprès du chargé de laboratoire (tâche S-05 de la feuille de route).

- Le pion adverse bloque-t-il le déplacement comme une case détruite ?
- Une case à détruire doit-elle être « visible » depuis le pion adverse (aucune case détruite entre les deux), ou la distance suffit-elle ?
- Le nombre de cases détruites qui détermine la phase est-il compté avant le coup en cours ?
- Que se passe-t-il si un joueur peut se déplacer mais qu'aucune case n'est destructible ?

## Protocole de communication

Chaque message du serveur commence par un code de commande.

| Code | Signification | Exemple |
|---|---|---|
| 0 | Nouvelle partie : version du protocole, lignes, colonnes, temps par coup (ms), couleur (0 rouge, 1 noir) | `0 2 12 12 5000 0` |
| 1 | Premier message au joueur rouge, suivi des 144 cases du plateau initial | `1 0 0 0 0 0 3 0 ...` |
| 2 | Premier message au joueur noir, suivi des 144 cases du plateau initial | `2 0 0 0 0 0 3 0 ...` |
| 3 | Demande du prochain coup, suivi du dernier coup adverse | `3 G1-E3-C12` |
| 4 | Le coup envoyé est invalide, le serveur attend un nouveau coup | `4` |
| 5 | Fin de partie : `WIN`, `LOSS`, `DRAW` ou `TIMEOUT`, suivi du dernier coup | `5 WIN G1-E3-C12` |

Valeurs des cases du plateau :

| Valeur | Contenu |
|---|---|
| 0 | Case vide |
| 1 | Case détruite |
| 3 | Pion noir |
| 5 | Pion rouge |

Le plateau est transmis ligne par ligne en commençant par la rangée 12 (haut du plateau). La classe `Board` conserve les cases dans l'ordre du message : la case de la colonne `x` (`0` = `A`) et de la ligne `y` (`0` = rangée 12, donc rangée = 12 - y) est à l'indice `y * 12 + x` de `Board.cells`.

Un coup est composé de trois cases : départ, arrivée, case détruite. Le serveur accepte les formats `G1-E3-C12` et `G1E3C12`. Quand le client joue les rouges, le premier message `3` contient le coup factice `A8-A8`, puisque l'adversaire n'a pas encore joué.

## Structure du dépôt

- `client/Client.java` : point d'entrée (`main`). Exemple d'utilisation de `GameConnection` à modifier pour intégrer l'IA.
- `client/GameConnection.java` : gestion du protocole réseau, fournie par le cours. Ne devrait pas avoir à être modifiée.
- `client/Board.java`, `Move.java`, `MoveGenerator.java`, `Evaluator.java`, `AlphaBeta.java` : moteur de jeu et IA.
- `test/Tests.java` : tests du moteur de jeu.
- `isolation.pdf` : énoncé du laboratoire.
- `ROADMAP.md` : tâches par point de contrôle, responsables et journal des contributions.
- `CONTRIBUTING.md` : règles de travail en équipe.
- `.github/` : gabarits d'issues et de pull requests.

L'architecture et les signatures de ces classes sont décrites dans [ROADMAP.md](ROADMAP.md#architecture-proposée).

## Installation

### Prérequis

- JDK 17 ou plus récent.
- Le serveur de jeu, à télécharger sur Moodle (version Windows ou macOS). Sous Windows, l'extraire dans le dossier `isolation-win11/` à la racine du projet. Ce dossier est ignoré par Git (environ 75 Mo de binaires).

### Ouvrir le projet dans IntelliJ IDEA

1. `File > Open` et choisir le dossier du dépôt.
2. Clic droit sur le dossier `client` puis `Mark Directory as > Sources Root`.
3. `File > Project Structure > Project` : choisir un JDK 17 ou plus récent.

La configuration de l'IDE (`.idea/`, `*.iml`) n'est pas versionnée afin d'éviter les conflits entre les postes des membres.

## Compilation et exécution

Depuis la racine du dépôt :

```sh
javac -encoding UTF-8 --release 17 -d out client/*.java
jar --create --file Client-eq307.jar --main-class Client -C out .
java -jar Client-eq307.jar [hote] [port]
```

Par défaut, le client se connecte à `localhost` sur le port `8888`.

L'option `--release 17` garantit que le `.jar` s'exécute aussi sur une machine du laboratoire équipée d'une version de Java plus ancienne que celle utilisée pour compiler.

Sous Windows, la commande `jar` n'est pas toujours dans le `PATH`. Elle se trouve dans le dossier `bin` du JDK, par exemple `"C:\Program Files\Java\jdk-26.0.1\bin\jar.exe"`. Il est aussi possible de générer le `.jar` depuis IntelliJ (`File > Project Structure > Artifacts > + > JAR > From modules with dependencies`, classe principale `Client`).

Les fichiers `.class` et `.jar` ne sont pas versionnés. Le `.jar` remis pour un point de contrôle ou pour le tournoi est publié dans une release GitHub (voir [CONTRIBUTING.md](CONTRIBUTING.md#7-versions-remises)).

## Tests

Les tests du moteur de jeu sont dans `test/Tests.java` et n'utilisent aucune bibliothèque externe. Depuis la racine du dépôt :

```sh
javac -encoding UTF-8 --release 17 -d build client/*.java test/*.java
java -cp build Tests
```

Le programme affiche chaque test en échec et se termine avec le code 1 s'il y en a au moins un. Les tests sont compilés dans `build/` pour ne pas se retrouver dans le `.jar`. Dans IntelliJ, marquer le dossier `test` comme `Test Sources Root` puis exécuter la méthode `main` de `Tests`.

## Tester contre le serveur

1. Lancer `isolation-win11/boardgame/BoardGame.exe`.
2. Choisir `Réseau` pour le joueur que doit incarner le client et `Ordinateur` (niveau 1, 2 ou 3) pour l'autre.
3. Vérifier le port (8888 par défaut) puis cliquer sur `Start`.
4. Lancer le client : `java -jar Client-eq307.jar`.

Lors d'une partie entre deux joueurs réseau, le client connecté depuis le plus longtemps joue les rouges.

Pour évaluer une modification de l'IA, utiliser le mode batch : régler le nombre de parties avant de démarrer. Le serveur enchaîne les parties et affiche le nombre de victoires de chaque couleur et de parties nulles. Une seule partie ne permet pas de conclure, il faut comparer sur un nombre suffisant de parties, en jouant les deux couleurs.

## Barème

| Élément | Points |
|---|---|
| Tic tac toe (laboratoire précédent) | 3 |
| Point de contrôle 1 | 1 |
| Point de contrôle 2 (niveau 1) | 2 |
| Battre le serveur au niveau 2 | 2 |
| Battre le serveur au niveau 3 (bonus) | (2) |
| Performance dans le tournoi | 4 |
| Rapport de laboratoire | 3 |
| **Total** | **15** |

Les points bonus ne permettent pas de dépasser 15/15.

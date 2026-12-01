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

### Règles vérifiées contre le serveur

Ces cas ne sont pas décrits explicitement dans l'énoncé. Ils ont été tranchés le 8 novembre 2026 (tâche S-05) en faisant jouer deux clients Réseau l'un contre l'autre sur le serveur, pendant près de 300 parties : tous les coups produits par `MoveGenerator` ont été acceptés, et des dizaines de milliers de coups hors générateur ont été refusés (message 4).

- **Le pion adverse bloque le déplacement** comme une case détruite : on ne peut ni le traverser ni s'y arrêter.
- **Aucune ligne de vue n'est exigée** pour détruire : une case à la bonne distance peut être détruite même si une case détruite ou un pion se trouve entre elle et le pion adverse.
- **La phase dépend du nombre de cases détruites avant le coup en cours** : avec 9 cases détruites, on est encore en phase 1 ; avec 19, encore en phase 2.
- **Les cases destructibles se calculent « pion soulevé »**, c'est-à-dire sur le plateau où le pion qui joue a quitté sa case de départ mais n'est pas encore posé :
  - la case que le pion vient de quitter peut être détruite ;
  - la case d'arrivée compte comme libre pour choisir la distance (le repli de 3 à 2 puis à 1 n'a lieu que si aucune case libre n'existe à la distance demandée, case d'arrivée comprise) ;
  - la case d'arrivée ne peut pas être détruite. Un déplacement dont la seule case destructible serait sa propre case d'arrivée est donc refusé par le serveur, quelle que soit la case détruite proposée.
- Le cas d'un joueur qui peut déplacer son pion mais n'a aucun coup complet valide n'a pas été observé. `MoveGenerator.moves` retourne alors une liste vide : l'IA doit traiter cette position comme perdue.

## Protocole de communication

Chaque message du serveur commence par un code de commande.

| Code | Signification | Exemple |
|---|---|---|
| 0 | Nouvelle partie : version du protocole, lignes, colonnes, temps par coup (ms), couleur (0 rouge, 1 noir) | `0 2 12 12 5000 0` |
| 1 | Premier message au joueur rouge, suivi des 144 cases du plateau initial. Le rouge doit alors jouer son premier coup | `1 0 0 0 0 0 3 0 ...` |
| 2 | Premier message au joueur noir, suivi des 144 cases du plateau initial | `2 0 0 0 0 0 3 0 ...` |
| 3 | Demande du prochain coup, suivi du dernier coup adverse | `3 G1 - E3 - C12` |
| 4 | Le coup envoyé est invalide, le serveur attend un nouveau coup | `4` |
| 5 | Fin de partie : `WIN`, `LOSS`, `DRAW` ou `TIMEOUT`, suivi du dernier coup | `5 WIN G1 - E3 - C12` |

Valeurs des cases du plateau :

| Valeur | Contenu |
|---|---|
| 0 | Case vide |
| 1 | Case détruite |
| 3 | Pion noir |
| 5 | Pion rouge |

Le plateau est transmis ligne par ligne en commençant par la rangée 12 (haut du plateau). La classe `Board` conserve les cases dans l'ordre du message : la case de la colonne `x` (`0` = `A`) et de la ligne `y` (`0` = rangée 12, donc rangée = 12 - y) est à l'indice `y * 12 + x` de `Board.cells`.

Un coup est composé de trois cases : départ, arrivée, case détruite. Le serveur accepte les formats `G1-E3-C12` et `G1E3C12`, mais il transmet les coups avec des espaces (`G1 - E3 - C12`) ; `Move.parse` lit ces trois formats.

L'énoncé indique que le rouge reçoit le coup factice `3 A8-A8` avant son premier coup. Le serveur actuel (protocole 2) ne l'envoie pas : le rouge doit jouer dès la réception du message `1`, comme le fait `Client.java`. `Move.parse` reconnaît tout de même `A8-A8` (il retourne `null`) au cas où une autre version du serveur l'enverrait.

Comportement du client sur les cas particuliers :

- **Coup adverse invalide (CP2-03)** : chaque coup reçu dans le message 3 est comparé aux coups valides de l'adversaire (`Client.playOpponentMove`). Un coup invalide est signalé à la console (« Coup adverse invalide selon nos règles »). Comme le serveur est l'arbitre et l'a accepté, il est quand même appliqué s'il déplace bien le pion adverse, pour que notre plateau reste celui du serveur.
- **Coup refusé, message 4 (CP2-04)** : le client annule son coup sur le plateau et envoie aussitôt un autre coup valide, jamais un coup déjà refusé (`Client.replacement`, testé dans le groupe CP2-04).
- **Fin de partie, message 5** : le résultat (`WIN`, `LOSS`, `DRAW` ou `TIMEOUT`) est affiché, puis le client attend la partie suivante sur la même connexion.
- **Message illisible ou inattendu** : il est ignoré (« Message ignoré ») et n'arrête jamais le client ; au pire la partie en cours est perdue.

## Structure du dépôt

- `client/Client.java` : point d'entrée (`main`). Suit la partie sur un `Board`, joue les coups choisis par `AlphaBeta` dans le temps permis par le serveur et affiche après chacun de ses coups le temps écoulé depuis la demande du serveur, la profondeur atteinte (`AlphaBeta.depthReached`), le nombre de positions explorées (`AlphaBeta.nodes`) et le plateau (`Board.toString`).
- `client/GameConnection.java` : gestion du protocole réseau, fournie par le cours. Ne devrait pas avoir à être modifiée.
- `client/Board.java`, `Move.java`, `MoveGenerator.java`, `Evaluator.java`, `AlphaBeta.java` : moteur de jeu et IA.
- `test/Tests.java` : tests du moteur de jeu ; `test/Demo.java` : démonstration en direct contre le serveur ; `test/Arena.java` : arbitre local qui fait jouer deux versions du client l'une contre l'autre.
- `Build.java` : commandes du projet (tests, génération du `.jar`, lancement du client).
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

Depuis la racine du dépôt, avec un JDK 17 ou plus récent (aucun autre outil à installer) :

| Commande | Effet |
|---|---|
| `java Build.java test` | Compile et lance les tests |
| `java Build.java test --debug` | Idem, avec le détail de chaque vérification |
| `java Build.java test --plateaux` | Idem, et écrit les positions testées pour les ouvrir dans le serveur |
| `java Build.java jar` | Génère `Client-eq307.jar` |
| `java Build.java run [hote] [port]` | Génère `Client-eq307.jar` puis lance le client |
| `java Build.java demo [pause en ms]` | Fait jouer deux joueurs au hasard contre le serveur, pour suivre les coups en direct |
| `java Build.java demo [pause en ms] --solo` | Un seul joueur au hasard, contre un humain ou l'ordinateur du serveur |
| `java Build.java arena A.jar B.jar [parties] [ms par coup]` | Fait jouer deux versions du client l'une contre l'autre, sans le serveur (voir [Comparer deux versions de l'IA](#comparer-deux-versions-de-lia)) |

`Build.java` joue le rôle des scripts d'un `package.json`. Il appelle `javac` et `jar` directement depuis le JDK, donc la commande `jar` n'a pas besoin d'être dans le `PATH` (elle n'y est souvent pas sous Windows). Chaque commande se termine avec le code 1 en cas d'échec.

Par défaut, le client se connecte à `localhost` sur le port `8888`. Une fois le `.jar` généré, `java -jar Client-eq307.jar [hote] [port]` le lance directement, comme lors de la correction.

La compilation utilise l'option `--release 17` : le `.jar` s'exécute aussi sur une machine du laboratoire équipée de Java 17, même s'il a été compilé avec une version plus récente.

Les fichiers `.class` et `.jar` ne sont pas versionnés. Le `.jar` remis pour un point de contrôle ou pour le tournoi est publié dans une release GitHub (voir [CONTRIBUTING.md](CONTRIBUTING.md#7-versions-remises)).

## Tests

Les tests du moteur de jeu et de l'IA sont dans `test/Tests.java` et n'utilisent aucune bibliothèque externe. Ils sont regroupés par tâche de la feuille de route (CP1-01 à CP1-12, CP2-01 à CP2-04, T-04). Le groupe CP1-10 vérifie aussi qu'alpha-bêta, avec sa table de transposition, choisit le même coup que Minimax à profondeur égale en explorant moins de positions, sur des positions de parties aléatoires. Le groupe CP2-01 vérifie qu'un coup valide est rendu dans le temps permis, même très court, sans abîmer le plateau.

- `java Build.java test` affiche seulement les vérifications en échec, avec leur groupe, le résultat attendu et le résultat obtenu, puis un bilan (nombre de vérifications et durée). La commande se termine avec le code 1 s'il y a au moins un échec.
- `java Build.java test --debug` affiche en plus chaque vérification réussie avec ce que le moteur a produit (par exemple la liste des cases d'arrivée), le bilan et la durée de chaque groupe, et des statistiques sur les parties aléatoires, dont le nombre moyen de coups possibles par position (facteur de branchement de la recherche).

Les tests sont compilés dans `build/`, séparément de `out/`, pour ne pas se retrouver dans le `.jar`. Dans IntelliJ, marquer le dossier `test` comme `Test Sources Root` puis exécuter la méthode `main` de `Tests`, avec `--debug` comme argument du programme pour le mode détaillé.

### Voir une position de test dans le serveur

1. `java Build.java test --plateaux` écrit chaque position testée dans `build/plateaux/`, dans un fichier nommé d'après la vérification, par exemple `CP1-04-02 figure 2 (b), les cases détruites bloquent.brd`. Avec `--debug` en plus, chaque vérification affiche le nom de son fichier.
2. Dans `BoardGame.exe`, mettre les deux joueurs sur `Humain` pour pouvoir jouer à la main.
3. Cliquer sur la petite flèche à droite du bouton Start, puis `Démarrer depuis un plateau...`, et choisir le fichier dans `build/plateaux/`.
4. La position s'affiche, avec le bon joueur au trait. On peut y jouer des coups à la main pour voir ce que le serveur accepte.

Format d'un fichier `.brd` (vérifié en chargeant des fichiers dans le serveur) : une première ligne avec le joueur qui doit jouer (`0` rouge, `1` noir), puis les 12 rangées, de la rangée 12 à la rangée 1, avec les mêmes valeurs que le protocole (`0` libre, `1` détruite, `3` pion noir, `5` pion rouge), séparées par des espaces.

## Tester contre le serveur

1. Lancer `isolation-win11/boardgame/BoardGame.exe`.
2. Choisir `Réseau` pour le joueur que doit incarner le client et `Ordinateur` (niveau 1, 2 ou 3) pour l'autre.
3. Vérifier le port (8888 par défaut) puis cliquer sur `Start`.
4. Lancer le client : `java Build.java run` (ou `java -jar Client-eq307.jar` si le `.jar` est déjà généré).

Lors d'une partie entre deux joueurs réseau, le client connecté depuis le plus longtemps joue les rouges.

### Voir une partie en direct

`java Build.java demo` connecte un ou deux joueurs au serveur, qui jouent des coups valides choisis au hasard parmi ceux de `MoveGenerator`. Une pause entre les coups (500 ms par défaut) permet de suivre la partie coup par coup dans la fenêtre du serveur, et la console affiche chaque coup avec le nombre de coups possibles et de cases détruites.

1. Dans `BoardGame.exe`, choisir les joueurs et le nombre de parties, puis cliquer sur `Start` :
   - les deux joueurs sur `Réseau` : la démo joue les deux couleurs ;
   - un seul joueur sur `Réseau` et l'autre sur `Humain` (on joue à la souris dans le serveur) ou `Ordinateur` (niveau 1, 2 ou 3) : la démo joue la couleur du joueur `Réseau`.
2. Lancer `java Build.java demo` (deux joueurs Réseau) ou `java Build.java demo --solo` (un seul). Ajouter une pause en millisecondes pour ralentir, par exemple `java Build.java demo 1500 --solo`.
3. À la fin des parties, arrêter la démo avec Ctrl+C.

Le serveur fourni par le cours plante parfois (erreur dans `Qt6Core.dll`) quand des clients se déconnectent brusquement, surtout les deux joueurs à la fois : il suffit alors de le relancer.

La pause est limitée à la moitié du temps par coup du serveur, pour ne jamais perdre au temps. `test/Demo.java` suit le même déroulement que `Client` (lecture du plateau, application du coup adverse puis du sien, parties enchaînées sans redémarrer), mais avec des coups au hasard au lieu de `AlphaBeta.bestMove`.

Pour évaluer une modification de l'IA, utiliser le mode batch : régler le nombre de parties avant de démarrer. Le serveur enchaîne les parties et affiche le nombre de victoires de chaque couleur et de parties nulles. Une seule partie ne permet pas de conclure, il faut comparer sur un nombre suffisant de parties, en jouant les deux couleurs.

## Fonctionnement de l'IA

À chaque demande de coup (message 3, ou message 1 pour le premier coup des rouges), `Client` appelle `AlphaBeta.bestMoveUntil` avec une échéance : le temps reçu dans le message 0, moins une réserve de 10 % (au moins 150 ms) pour l'envoi du coup et les écarts d'horloge. À 5 s par coup, la recherche dure donc 4,5 s.

| Technique | Tâche | Où | Effet mesuré |
|---|---|---|---|
| Minimax avec élagage alpha-bêta | CP1-09, CP1-10 | `AlphaBeta.alphaBeta` | Même coup que Minimax, environ 29 % de ses positions |
| Approfondissement itératif borné par le temps | CP2-01, CP2-02 | `AlphaBeta.bestMoveUntil` | Profondeur 1, 2, 3, ... jusqu'à l'échéance ; toujours un coup valide |
| Table de transposition (clé de Zobrist) | T-04 | `tableKey` et tableaux voisins | 68 victoires sur 120 contre la version sans table |
| Tri des coups par évaluation, quand il reste au moins 3 demi-coups | T-01 | `orderMoves` | 3 fois moins de positions à profondeur fixe |
| Meilleur coup de l'itération interrompue | T-01 | `AlphaBeta.rootBest` | 63 victoires sur 100 |
| Coups killer | T-01 | `AlphaBeta.killer` | Profondeur 5 atteinte avec 3 fois moins de positions, mêmes coups |
| Table des rayons, mobilité sans tableau, deux mobilités par feuille | T-06 | `Board.rays`, `MoveGenerator.mobility` | Recherche environ 2 fois plus rapide, mêmes coups |

L'évaluation (`Evaluator`) est la différence de mobilité : nombre de cases d'arrivée du joueur moins celles de l'adversaire, et `WIN` ou `-WIN` quand un pion est bloqué. Les variantes plus riches essayées (voir le tableau ci-dessous) ont toutes fait moins bien : à temps égal, chercher un demi-coup plus loin vaut plus qu'une évaluation plus fine.

Bilan au 30 novembre, version `eb3aeeb` (ou `a39155f`, mêmes coups, plus lente) : 80 victoires sur 100 contre la version du 25 novembre, et contre le serveur à 5 s par coup, 10 victoires sur 10 au niveau 2 et 8 sur 10 au niveau 3 (5 sur 5 en rouge, 3 sur 5 en noir), sans dépassement de temps. Sur le ladder du cours (https://log200.thevhome.com/, parties à 1000 ms contre les autres équipes), cette version est 23e sur 39 avec un Elo de 1968 après 614 parties, contre 1686 pour la version du 25 novembre.

Recherche sur plusieurs fils (« Lazy SMP », T-06) : essayée le 30 novembre et **non retenue**. Une recherche par processeur logique moins un (15 sur notre machine), chacune avec sa copie du plateau, toutes partageant une table de transposition sans verrou. À 1 s par coup, les 15 fils explorent 4 fois plus de positions, mais finissent presque la même profondeur (4,78 contre 4,73) : ils refont surtout le même travail. Faire commencer chaque fil par un coup de racine différent fait monter la profondeur à 4,94, mais cette version perd contre la version à un fil (37 parties sur 96, machine à court de mémoire pendant la série). Le code est gardé sur la branche `t06-multithread`.

## Comparer deux versions de l'IA

Procédure standard (T-07) pour décider si une modification de l'IA est conservée. Elle utilise `test/Arena.java`, un arbitre local qui parle le même protocole que le serveur : il lance les deux `.jar` avec `java -jar`, comme lors de la correction, et leur fait jouer toutes les parties sur la même connexion.

1. Générer le `.jar` de la version de référence (par exemple `main`) et le copier sous un autre nom à la racine, par exemple `ref.jar` (les `.jar` sont ignorés par Git). Faire de même pour la nouvelle version, par exemple `nouveau.jar`.
2. `java Build.java arena nouveau.jar ref.jar 100 400` : 100 parties à 400 ms par coup, environ 25 minutes. Les parties 2k et 2k+1 partent de la même ouverture, la nouvelle version jouant les rouges dans l'une et les noirs dans l'autre. La première paire part de la position de l'énoncé, les suivantes y ajoutent deux demi-coups au hasard (graine fixe : la même série d'ouvertures à chaque comparaison).
3. Lire le bilan : victoires de chaque version (en rouge et en noir), coup le plus long, dépassements de temps, coups refusés et profondeur moyenne atteinte. La console de chaque client est dans `build/arena/`.
4. Règle de décision sur 100 parties : la nouvelle version est meilleure si elle gagne au moins 60 parties. Entre 41 et 59, la différence n'est pas mesurable : l'écart type d'un score de 50 % sur 100 parties est de 5 parties, et 60 en représente deux.
5. Avant de garder la version, la confirmer à 5000 ms par coup (le temps du tournoi) sur une vingtaine de parties, puis contre le serveur en mode batch (niveaux 2 et 3, dans les deux couleurs).
6. Ajouter une ligne au tableau ci-dessous.

| Date | Version A | Version B | Parties | ms par coup | Victoires de A | Profondeur moyenne A / B | Conclusion |
|---|---|---|---|---|---|---|---|
| 2026-11-21 | Approfondissement itératif (CP2-02) | La même | 20 | 1000 | 9 | 4,2 / 4,2 | Aucun dépassement de temps, coup le plus long 862 ms |
| 2026-11-21 | Table de transposition (T-04) | Sans table (CP2-02) | 20 | 500 | 9 | 4,2 / 3,8 | Pas de différence mesurable |
| 2026-11-21 | Table de transposition (T-04) | Sans table (CP2-02) | 100 | 400 | 59 | 4,0 / 3,7 | Conservée : 68 victoires sur 120 avec la ligne précédente |
| 2026-11-21 | Partition (T-03) | Sans partition (T-04) | 40 | 300 | 17 | 3,6 / 3,8 | Pas de différence mesurable |
| 2026-11-21 | Partition (T-03) | Sans partition (T-04) | 100 | 400 | 43 | 3,7 / 4,0 | Moins bonne |
| 2026-11-21 | Partition vérifiée après 30 cases détruites | Sans partition (T-04) | 100 | 400 | 43 | 3,9 / 4,1 | Moins bonne : partition retirée (103 victoires sur 240 en tout) |
| 2026-11-21 | Mobilité moins 2 fois celle de l'adversaire | Partition (T-03) | 40 | 300 | 19 | 3,5 / 3,6 | Pas de différence mesurable |
| 2026-11-21 | Mobilité moins 2 fois celle de l'adversaire | Partition (T-03) | 100 | 400 | 48 | 3,7 / 3,8 | Pas de différence mesurable |
| 2026-11-21 | 2 fois la mobilité moins celle de l'adversaire | Partition (T-03) | 40 | 300 | 19 | 3,6 / 3,6 | Pas de différence mesurable |
| 2026-11-21 | Mobilité + 2 fois les cases voisines libres | Partition (T-03) | 100 | 400 | 30 | 3,7 / 3,7 | Nettement moins bonne |
| 2026-11-21 | Mobilité + centralité | Partition (T-03) | 100 | 400 | 46 | 3,8 / 3,8 | Pas de différence mesurable |
| 2026-11-21 | Mobilité + cases libres du carré 5 x 5 autour du pion | Partition (T-03) | 100 | 400 | 46 | 3,7 / 3,8 | Pas de différence mesurable |
| 2026-11-21 | Mobilité pondérée par la distance (1, 2, 3) | Sans partition (T-04) | 100 | 400 | 44 | 3,9 / 4,1 | Pas de différence mesurable |
| 2026-11-30 | Tri des coups, seuil 3 (T-01) | Sans tri (`3ad1cc4`) | 100 | 400 | 55 | 4,2 / 4,1 | Pas de différence mesurable ; gardé, car il divise par 3 les positions explorées à profondeur fixe. Un dépassement de temps (557 ms), pendant que la machine faisait tourner une douzaine de JVM |
| 2026-11-30 | Tri des coups, seuil 2 | Seuil 3 (T-01) | 100 | 400 | 50 | 4,3 / 4,2 | Pas de différence mesurable : seuil 3 gardé |
| 2026-11-30 | Meilleur coup de l'itération interrompue gardé (T-01) | Seuil 3 (T-01) | 100 | 400 | 63 | 4,2 / 4,2 | Conservé. Un dépassement de temps (516 ms), pendant que la machine faisait tourner une douzaine de JVM |
| 2026-11-30 | Réduction des coups tardifs (LMR) : au-delà du 4e coup trié, un demi-coup de moins | Itération interrompue, table des rayons, coups killer | 24 | 400 | 5 | - | Nettement moins bonne : série arrêtée, LMR abandonnée |
| 2026-11-30 | Version `a39155f` : itération interrompue, table des rayons, coups killer | Version du 25 novembre (tri des coups, seuil 3) | 100 | 400 | 80 | 4,6 / 4,2 | Bilan de la soirée : nettement meilleure, aucun dépassement de temps |
| 2026-11-30 | 15 fils (Lazy SMP), table partagée sans verrou | Un fil (`eb3aeeb`) | 100 | 400 | 55 | 4,5 / 4,5 | Pas de différence mesurable |
| 2026-11-30 | 15 fils, chaque fil d'aide commence par un coup de racine différent | Un fil (`eb3aeeb`) | 96 | 400 | 37 | - | Moins bonne (série arrêtée à 96 parties : mémoire de la machine épuisée) ; multithread non retenu |
| 2026-12-01 | Mobilité + territoire, calculé un demi-coup au-dessus des feuilles (T-02) | Un fil (`eb3aeeb`) | 29 | 1000 | 6 | 4,0 / 4,7 (banc) | Nettement moins bonne : série arrêtée |
| 2026-12-01 | Mobilité + territoire, calculé deux demi-coups au-dessus des feuilles | Un fil (`eb3aeeb`) | 31 | 1000 | 10 | 4,6 / 4,7 (banc) | Nettement moins bonne : série arrêtée |
| 2026-12-01 | Mobilité + territoire / 2, deux demi-coups au-dessus des feuilles | Un fil (`eb3aeeb`) | 40 | 1000 | 14 | 5,0 / 5,1 | Moins bonne |
| 2026-12-01 | Mobilité + territoire / 4, deux demi-coups au-dessus des feuilles | Un fil (`eb3aeeb`) | 40 | 1000 | 10 | 5,0 / 5,1 | Moins bonne : territoire abandonné pour le tournoi |

Accélérations sans changement de coup (30 novembre) : la table des rayons (T-06) et les coups killer (T-01) laissent le coup choisi identique à profondeur égale ; elles se mesurent donc au temps. Sur 63 positions de parties au hasard, approfondissement itératif jusqu'à la profondeur 5 : la table des rayons rend la recherche environ 1,6 fois plus rapide (même nombre de positions explorées), puis les coups killer font passer de 509 M à 158 M positions et de 92 s à 37 s, avec les mêmes 63 coups choisis.

Bilan des heuristiques (T-02) : aucune variante ne bat la différence de mobilité de CP1-08, qui reste l'évaluation retenue. Les gains mesurés viennent tous de la recherche : table de transposition (T-04), puis, le 30 novembre, itération interrompue et accélérations (T-01, T-06). Les ouvertures étant tirées au hasard, une série de 40 parties ne permet pas de conclure : seules les séries de 100 parties servent à décider.

## Démonstration du point de contrôle 1

À montrer : Minimax, l'élagage alpha-bêta et la fonction d'évaluation statique. Le `.jar` utilisé est celui de la release `cp1`.

1. `java Build.java test --debug` : le détail des groupes CP1-08 (évaluation), CP1-09 (Minimax) et CP1-10 (alpha-bêta) montre le coup gagnant trouvé, le piège évité à la profondeur 2, et qu'alpha-bêta choisit le même coup que Minimax en explorant environ 30 % de ses positions.
2. Dans `BoardGame.exe`, rouge sur `Réseau` et noir sur `Ordinateur` niveau 1, puis `Start`.
3. `java -jar Client-eq307.jar` : après chacun de ses coups, le client affiche le coup, le temps de recherche, le nombre de positions explorées et le plateau, identique à celui de la fenêtre du serveur.
4. Recommencer avec le client en noir.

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

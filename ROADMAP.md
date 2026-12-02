# Feuille de route

Ce document découpe le laboratoire en tâches regroupées selon les points de contrôle de l'énoncé. Il sert à se répartir le travail et à garder une trace de qui a fait quoi.

## Fonctionnement

- Chaque tâche a un identifiant unique (par exemple `CP1-04`) et une issue GitHub du même nom. Le lien sur l'identifiant mène à l'issue.
- **Prendre une tâche** : choisir une tâche « À faire » dont les dépendances sont terminées, s'assigner l'issue sur GitHub, puis inscrire son utilisateur GitHub dans la colonne Responsable et passer le statut à « En cours ».
- **Terminer une tâche** : dans la pull request qui livre la tâche, passer le statut à « Terminé ». La pull request ferme l'issue (`Closes #numéro`).
- Une tâche peut avoir plusieurs responsables (travail à deux) : les inscrire tous les deux.
- Les détails (branches, commits, pull requests) sont dans [CONTRIBUTING.md](CONTRIBUTING.md).

| Statut | Signification |
|---|---|
| À faire | Personne n'a encore pris la tâche |
| En cours | Au moins un membre est assigné et travaille sur la tâche |
| En revue | Une pull request est ouverte et attend une relecture |
| Terminé | La pull request est fusionnée dans `main` |
| Bloqué | La tâche attend une dépendance ou une réponse (préciser dans l'issue) |

Vues utiles sur GitHub :

- [Tâches non assignées](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues?q=is%3Aissue+is%3Aopen+no%3Aassignee)
- [Tâches par jalon](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/milestones)
- Tâches d'un membre : `is:issue assignee:UTILISATEUR` dans la recherche des issues.

## Échéances

Les mêmes dates sont configurées comme échéances des [jalons GitHub](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/milestones).

| Jalon | Date | Ce qui est évalué | Points |
|---|---|---|---|
| Point de contrôle 1 | 11 novembre 2026 | Minimax, élagage alpha-bêta, fonction d'évaluation statique de base | 1 |
| Point de contrôle 2 | 25 novembre 2026 | Parties en rouge et en noir contre le niveau 1, respect du temps, parties consécutives sans redémarrage | 2 |
| Tournoi (dernière séance) | 2 décembre 2026 | Performance au tournoi, victoires contre les niveaux 2 et 3 du serveur | 4 (tournoi) + 2 (niveau 2) + 2 en bonus (niveau 3) |
| Remise du rapport | 7 décembre 2026 | Modalités données vers la fin de la session | 3 |

Objectif suggéré : terminer la phase 0 (mise en place) avant la fin d'octobre, ce qui laisse environ deux semaines pour le point de contrôle 1.

## Architecture proposée

Découper le client en classes indépendantes permet de travailler en parallèle dès que les signatures sont fixées (tâche S-04).

| Classe | Responsabilité | Tâches |
|---|---|---|
| `Board` | Plateau, positions des pions, nombre de cases détruites, application et annulation d'un coup | CP1-01, CP1-03, T-06 |
| `Move` | Coup (départ, arrivée, case détruite), conversion depuis et vers la notation `G1-E3-C12` | CP1-02 |
| `MoveGenerator` | Génération des déplacements, des cases à détruire et des coups complets, validation d'un coup | CP1-04 à CP1-06, CP2-03, T-05 |
| `Evaluator` | Fonctions d'évaluation (heuristiques) | CP1-08, T-02, T-03 |
| `AlphaBeta` | Minimax, élagage alpha-bêta, approfondissement itératif, gestion du temps | CP1-09, CP1-10, CP2-01, CP2-02, T-01, T-04 |
| `Client` | Boucle réseau : lit les messages du serveur et appelle l'IA | CP1-11, CP2-04, CP2-05 |

### Signatures retenues (S-04)

Toutes les classes sont dans `client/`, dans le paquetage par défaut. Un joueur est désigné par `GameConnection.RED` (0) ou `GameConnection.BLACK` (1) ; son adversaire est `1 - joueur`. Une case est désignée par son indice dans `Board.cells`.

```java
final class Board {
    static final int EMPTY = 0, DESTROYED = 1, BLACK_PAWN = 3, RED_PAWN = 5; // valeurs du serveur
    final int cols, rows;
    final int[] cells;              // case (x, y) à l'indice y * cols + x, y = 0 : rangée du haut (rangée = rows - y)
    final int[] pawn = new int[2];  // case du pion de chaque joueur
    int destroyed;                  // nombre de cases détruites
    long hash;                      // clé de Zobrist de la position, tenue à jour par play et undo (T-04)
    final int[] rays;               // case voisine à 1, 2 ou 3 cases dans chaque direction, -1 hors du plateau (T-06)
    Board(int cols, int rows, String data); // data : valeurs reçues avec les messages 1 et 2
    void play(Move m);              // applique un coup
    void undo(Move m);              // annule le dernier coup appliqué
}

record Move(int from, int to, int destroy) {
    static Move parse(String text, Board b);  // "G1-E3-C12" ou "G1E3C12" ; null pour le coup factice "A8-A8"
    String notation(Board b);                 // "G1-E3-C12"
    static int square(String name, Board b);  // "G1" vers indice
    static String name(int square, Board b);  // indice vers "G1"
}

final class MoveGenerator {
    static int[] destinations(Board b, int player);  // cases d'arrivée du pion de player
    static int mobility(Board b, int player);        // nombre de cases d'arrivée, sans tableau (T-06)
    static int[] targets(Board b, int opponent);     // cases destructibles autour du pion adverse
    static List<Move> moves(Board b, int player);    // coups complets
}

final class Evaluator {
    static final int WIN = 1_000_000;                // position gagnée (-WIN : perdue), plus grand que toute mobilité
    static int evaluate(Board b, int player);        // positive si la position est favorable à player
}

final class AlphaBeta {
    static long nodes;                               // positions explorées par la dernière recherche
    static int depthReached;                         // profondeur de la dernière itération complète de bestMoveUntil
    static Move bestMoveUntil(Board b, int player, long deadline); // approfondissement itératif jusqu'à l'échéance (System.nanoTime)
    static Move bestMove(Board b, int player, int depth); // alpha-bêta à profondeur fixe, table vide au départ
    static Move bestMoveMinimax(Board b, int player, int depth); // Minimax sans élagage, référence des tests
}
```

## Phase 0 - Mise en place

| ID | Tâche | Dépend de | Responsable | Statut |
|---|---|---|---|---|
| [S-01](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/1) | Créer le dépôt GitHub, le README, la ROADMAP et les règles d'équipe | - | @DHMPROG | Terminé |
| [S-02](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/2) | Chaque membre : cloner le dépôt, configurer l'IDE, compiler et connecter le client au serveur | S-01 | @DHMPROG, @PeetaBread, @SillyBiIIy | Terminé |
| [S-03](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/3) | Compléter la section Équipe du README et le numéro d'équipe (eq307) | S-01 | @DHMPROG | Terminé |
| [S-04](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/4) | S'entendre sur l'architecture et les signatures des classes de base | S-01 | @DHMPROG | Terminé |
| [S-05](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/5) | Clarifier les règles ambiguës avec le serveur ou le chargé de laboratoire | S-02 | @DHMPROG | Terminé |

## Phase 1 - Point de contrôle 1

Objectif : démontrer un programme fonctionnel avec l'algorithme Minimax, l'élagage alpha-bêta et une fonction d'évaluation statique de base.

| ID | Tâche | Dépend de | Responsable | Statut |
|---|---|---|---|---|
| [CP1-01](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/6) | Classe Board : plateau 12x12, lecture du plateau initial, positions des pions | S-04 | @DHMPROG | Terminé |
| [CP1-02](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/7) | Classe Move : lecture et écriture des coups, conversion notation et indices | S-04 | @DHMPROG | Terminé |
| [CP1-03](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/8) | Appliquer et annuler un coup sur le plateau (make / unmake) | CP1-01, CP1-02 | @DHMPROG | Terminé |
| [CP1-04](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/9) | Générateur de déplacements : 1 à 3 cases dans les 8 directions | CP1-01 | @DHMPROG | Terminé |
| [CP1-05](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/10) | Générateur des cases à détruire selon la phase de jeu | CP1-01 | @DHMPROG | Terminé |
| [CP1-06](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/11) | Générateur de coups complets (déplacement + destruction) | CP1-04, CP1-05 | @DHMPROG | Terminé |
| [CP1-07](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/12) | Tests du générateur de coups | CP1-06 | @DHMPROG | Terminé |
| [CP1-08](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/13) | Fonction d'évaluation statique de base | CP1-06 | @PeetaBread | Terminé |
| [CP1-09](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/14) | Algorithme Minimax à profondeur fixe | CP1-03, CP1-06, CP1-08 | @SillyBiIIy | Terminé |
| [CP1-10](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/15) | Élagage alpha-bêta | CP1-09 | @SillyBiIIy | Terminé |
| [CP1-11](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/16) | Intégration de l'IA dans Client.java | CP1-03, CP1-10 | @DHMPROG | Terminé |
| [CP1-12](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/17) | Affichage console du plateau pour le débogage | CP1-01 | @DHMPROG | Terminé |
| [CP1-13](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/18) | Préparer la démonstration du point de contrôle 1 | CP1-11 | @DHMPROG | Terminé |

Répartition suggérée pour travailler en parallèle après S-04 : une personne sur `Board` et `Move` (CP1-01 à CP1-03, CP1-12), une personne sur le générateur de coups (CP1-04 à CP1-07), une personne sur l'IA (CP1-08 à CP1-10, en commençant par l'évaluation et Minimax sur des squelettes), puis intégration commune (CP1-11).

## Phase 2 - Point de contrôle 2

Objectif : le programme est testé en rouge et en noir, respecte le temps alloué pour chaque coup (sinon les points peuvent être perdus) et joue plusieurs parties consécutives sans être redémarré.

| ID | Tâche | Dépend de | Responsable | Statut |
|---|---|---|---|---|
| [CP2-01](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/19) | Gestion du temps par coup | CP1-10 | @DHMPROG | Terminé |
| [CP2-02](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/20) | Approfondissement itératif (iterative deepening) | CP2-01 | @DHMPROG | Terminé |
| [CP2-03](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/21) | Validation du coup reçu de l'adversaire | CP1-06 | @DHMPROG | Terminé |
| [CP2-04](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/22) | Gestion des messages 4 (coup invalide) et 5 (fin de partie) | CP1-11 | @PeetaBread | Terminé |
| [CP2-05](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/23) | Enchaîner plusieurs parties sans redémarrer le client | CP1-11 | @DHMPROG | Terminé |
| [CP2-06](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/24) | Tests complets comme joueur rouge et comme joueur noir | CP2-02, CP2-05 | @DHMPROG | Terminé |
| [CP2-07](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/25) | Générer Client-eq307.jar et le valider sur une machine du laboratoire | CP1-11 | @DHMPROG | Terminé |
| [CP2-08](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/26) | Tests en mode batch contre le serveur niveau 1 | CP2-06 | @DHMPROG | Terminé |
| [CP2-09](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/27) | Préparer la démonstration du point de contrôle 2 | CP2-07, CP2-08 | @DHMPROG | Terminé |

## Phase 3 - Performance et tournoi

Objectif : battre le serveur au niveau 2 (2 points), au niveau 3 (bonus de 2 points) et obtenir la meilleure performance possible au tournoi (4 points). Chaque amélioration doit être validée en mode batch (T-07) avant d'être conservée.

| ID | Tâche | Dépend de | Responsable | Statut |
|---|---|---|---|---|
| [T-01](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/28) | Ordonnancement des coups pour améliorer l'élagage | CP2-02 | @SillyBiIIy, @DHMPROG | Terminé |
| [T-02](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/29) | Heuristiques avancées | CP1-08 | @DHMPROG | Terminé |
| [T-03](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/30) | Détection de partition du plateau et fin de partie exacte | CP1-08 | @DHMPROG | Terminé |
| [T-04](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/31) | Table de transposition avec hachage de Zobrist | CP2-02 | @DHMPROG | Terminé |
| [T-05](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/32) | Réduire le facteur de branchement | CP1-06 | @SillyBiIIy | Terminé |
| [T-06](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/33) | Optimisation des structures de données | CP1-10 | @PeetaBread, @DHMPROG | Terminé |
| [T-07](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/34) | Procédure de comparaison de deux versions de l'IA | CP2-08 | @DHMPROG | Terminé |
| [T-08](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/35) | Battre le serveur au niveau 2 de façon fiable | T-01, T-02 | @DHMPROG, @PeetaBread, @SillyBiIIy | Terminé |
| [T-09](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/36) | Battre le serveur au niveau 3 (bonus) | T-08 | @DHMPROG, @PeetaBread, @SillyBiIIy | Terminé |
| [T-10](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/37) | Version finale pour le tournoi | T-08 | @DHMPROG, @PeetaBread, @SillyBiIIy | Terminé |

## Phase 4 - Rapport

Objectif : rapport de laboratoire (3 points). Les modalités seront précisées par le chargé de laboratoire.

| ID | Tâche | Dépend de | Responsable | Statut |
|---|---|---|---|---|
| [R-01](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/38) | Obtenir les modalités du rapport | - | - | À faire |
| [R-02](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/39) | Rapport : architecture et structures de données | R-01 | - | À faire |
| [R-03](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/40) | Rapport : algorithme de recherche et optimisations | R-01 | - | À faire |
| [R-04](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/41) | Rapport : heuristiques et résultats des tests | R-01, T-07 | - | À faire |
| [R-05](https://github.com/DHMPROG/LOG200-Laboratoire-Isolation/issues/42) | Relecture finale et remise du rapport | R-02, R-03, R-04 | - | À faire |

## Journal des contributions

Ajouter une ligne pour tout travail qui n'apparaît pas clairement dans le code ou les issues : séance de débogage en groupe, recherche, campagne de tests, résultats en mode batch, rédaction du rapport. Ce journal servira à rédiger la section du rapport sur la répartition du travail.

| Date | Membre(s) | Tâche | Description |
|---|---|---|---|
| 2026-10-21 | @DHMPROG | S-01 | Création du dépôt, du README, de la feuille de route et des règles d'équipe |
| 2026-10-21 | @DHMPROG | S-03 | Section Équipe, numéro d'équipe eq307 et dates des échéances |
| 2026-11-08 | @DHMPROG | S-04 | Signatures des classes de base et squelettes dans `client/` |
| 2026-11-08 | @DHMPROG | S-02 | Client compilé, `Client-eq307.jar` généré et premier coup joué à la console contre le serveur (niveau 1) |
| 2026-11-08 | @DHMPROG | S-05 | Règles ambiguës tranchées en faisant jouer deux clients Réseau l'un contre l'autre (près de 300 parties, voir README) |
| 2026-11-09 | @PeetaBread, @SillyBiIIy | S-02 | Dépôt cloné, client compilé et connecté au serveur sur leur poste |
| 2026-11-09 | @PeetaBread | CP1-08 | Fonction d'évaluation : mobilité du joueur moins celle de l'adversaire, `WIN` et `-WIN` pour les positions gagnées et perdues, et ses tests |
| 2026-11-09 | @SillyBiIIy | CP1-09 | Minimax à profondeur fixe dans `AlphaBeta`, qui préfère la victoire la plus rapide et la défaite la plus lente, et ses tests |
| 2026-11-09 | @DHMPROG | CP1-08, CP1-09 | Revue : la recherche ne s'arrêtait pas à la profondeur demandée (les tests ne se terminaient pas) et le noeud MIN passait le mauvais joueur ; correction et test d'un piège que seule la profondeur 2 évite |
| 2026-11-10 | @SillyBiIIy | CP1-10 | Élagage alpha-bêta dans `AlphaBeta`, avec coupure dès que beta <= alpha, et ses tests |
| 2026-11-10 | @DHMPROG | CP1-10 | Revue : le test « Alpha-Beta vs Minimax » comparait Minimax à lui-même ; vraie comparaison sur des positions de parties aléatoires, tests tactiques de CP1-09 appliqués à alpha-bêta, une seule racine pour les deux recherches et feuilles évaluées sans générer tous les coups (environ 4 fois plus rapide) |
| 2026-11-10 | @DHMPROG | CP1-11, CP1-12 | 4 parties contre le niveau 1, minuterie de 5 s, profondeur 3 : 1 victoire et 1 défaite dans chaque couleur ; aucun coup refusé, 25 ms par coup en moyenne et 142 ms au plus ; parties enchaînées sur la même connexion, plateau affiché après chaque coup |
| 2026-11-11 | @DHMPROG | CP1-10, CP1-13 | Nombre de positions explorées (`AlphaBeta.nodes`) affiché par le client et vérifié par les tests : sur les 109 recherches du test, alpha-bêta explore 29 % des positions de Minimax, et le test échoue si l'élagage est désactivé ; scénario de démonstration dans le README |
| 2026-11-11 | @DHMPROG | CP1-12, CP1-13 | Démonstration répétée avant la séance selon le scénario du README : tests, `.jar` et parties contre le niveau 1, plateau de la console conforme à la fenêtre du serveur |
| 2026-11-21 | @DHMPROG | CP2-01, CP2-02 | Approfondissement itératif borné par le temps reçu dans le message 0, moins une réserve de 10 % (au moins 150 ms) ; l'itération interrompue est abandonnée et la profondeur atteinte est affichée à chaque coup. 20 parties à 1 s contre notre propre client (arbitre T-07) : aucun dépassement, coup le plus long 862 ms |
| 2026-11-21 | @DHMPROG | T-07 | Arbitre local `test/Arena.java` (`java Build.java arena`) : même protocole que le serveur, couleurs alternées sur la même ouverture, coups vérifiés, dépassements comptés ; procédure et tableau des résultats dans le README |
| 2026-11-21 | @DHMPROG | T-04 | Table de transposition avec clé de Zobrist : profondeur 4 au lieu de 3 en 300 ms au départ ; 68 victoires sur 120 contre la version sans table |
| 2026-11-21 | @DHMPROG | T-03, T-02 | Partition et six variantes d'évaluation comparées en séries de 40 et 100 parties : aucune ne bat la différence de mobilité ; la partition (103 victoires sur 240) est retirée. Détail dans le README, section « Comparer deux versions de l'IA » |
| 2026-11-21 | @DHMPROG | CP2-06 | Séries contre le serveur niveau 1, pilotées par UI Automation : 1 s par coup, 10 victoires sur 10 en rouge et 10 sur 10 en noir ; 5 s par coup, 4 victoires sur 5 en rouge et 5 sur 5 en noir. Aucun dépassement de temps ni coup refusé, coup le plus long 4510 ms sur 5000 |
| 2026-11-21 | @DHMPROG | T-02, CP2-05 | Revue et audit du dépôt : un pion bloqué en partie par le pion adverse n'est plus évalué comme perdu, un message illisible n'arrête plus le client, tests du temps de recherche et de la table de transposition |
| 2026-11-24 | @PeetaBread | CP2-04 | Message 4 : notre coup est annulé et un autre coup valide est envoyé, sans jamais renvoyer un coup refusé ; message 5 : résultat affiché |
| 2026-11-24 | @DHMPROG | CP2-03, CP2-04 | CP2-03 repris (échéance du lendemain) : coup adverse vérifié et signalé s'il est invalide, appliqué quand même s'il déplace le pion adverse (le serveur fait foi), avec ses tests. CP2-03 et CP2-04 vérifiés de bout en bout avec un faux serveur : nouveau coup valide 13 ms après un message 4, coup adverse invalide signalé sans arrêt, deux parties sur la même connexion |
| 2026-11-25 | @DHMPROG | CP2-03, CP2-08 | CP2-03 : le coup adverse jugé invalide est de nouveau appliqué s'il part du pion adverse (le serveur fait foi) au lieu d'arrêter la partie ; 115 vérifications passent. Série finale avec le `.jar` présenté (T-01 compris), 5 s par coup contre le niveau 1 : 5 victoires sur 5 en rouge et 5 sur 5 en noir, sans redémarrer le client. Aucun dépassement de temps ni coup refusé, coup le plus long 4509 ms, profondeur moyenne 4,8 à 4,9 |
| 2026-11-30 | @DHMPROG | CP2-03, CP2-04, CP2-05, T-01 | Corrections de la revue du 25 novembre : garde inutile retirée au message 3, une ligne du serveur qui ne commence pas par un nombre est ignorée au lieu d'arrêter le client (vérifié avec un faux serveur), reprise après un message 4 sortie dans `Client.replacement` et testée, test du piège porté à la profondeur 4 pour que le tri des coups y tourne, javadoc du tri. 118 vérifications passent |
| 2026-11-30 | @DHMPROG | T-01, T-06 | Le meilleur coup de l'itération interrompue est gardé (63 victoires sur 100 contre la version précédente). Table des rayons et mobilité sans tableau (profil : 70 % du temps passait dans le calcul des cases voisines), puis coups killer : profondeur 5 atteinte 2,5 fois plus vite avec les mêmes coups choisis. Seuil du tri à 2 et réduction des coups tardifs (LMR) essayés et écartés. Ladder log200.thevhome.com : notre .jar du 25 novembre classé 33e sur 38, Elo provisoire 1594 après 8 parties |
| 2026-11-30 | @DHMPROG | T-08, T-09, T-06 | Version `a39155f` contre le serveur à 5 s par coup (niveau choisi à la main, relu avant Start) : niveau 2, 5 victoires sur 5 en rouge et 5 sur 5 en noir ; niveau 3, 5 sur 5 en rouge et 3 sur 5 en noir (18 victoires sur 20 en tout). Aucun dépassement, coup le plus long 4591 ms. Dans les 2 défaites, la défaite forcée n'est vue que 4 coups avant la fin, à la profondeur 7 à 9 : la partie se perd en fin de partie, au-delà de notre horizon |
| 2026-11-30 | @DHMPROG | T-06 | Recherche sur plusieurs fils (Lazy SMP) essayée pour les machines i7 vPro du labo : un fil par processeur logique moins un, copie du plateau par fil, table de transposition partagée sans verrou (clé combinée aux données). 15 fils contre un fil : 55 victoires sur 100 (pas mesurable) ; avec un coup de racine différent par fil d'aide, profondeur 4,94 contre 4,73 à 1 s mais 37 victoires sur 96. Table à deux cases par entrée : aucun gain. Non retenue ; code gardé sur la branche `t06-multithread`. Version du tournoi : `eb3aeeb` (un fil) |
| 2026-12-01 | @DHMPROG | T-10 | Ladder : la version `eb3aeeb` (build `d2d6bf83`, même empreinte que le .jar) est 23e sur 39, Elo 1968 après 614 parties (250 victoires), contre 1686 et 31e pour la version du 25 novembre. Documents de travail versionnés : PLAN-TOURNOI, REVUE-ET-AUDIT, POINT-DE-CONTROLE-1 et 2, CP2-RESTE-A-FAIRE |
| 2026-12-01 | @DHMPROG | CP2-07, T-10 | `.jar` de la version `eb3aeeb` lancé avec Java 17.0.18 (`java -jar`, comme sur les machines du labo) par l'arbitre : 6 parties complètes à 5 s par coup contre la version du 25 novembre, 4 victoires, aucun dépassement de temps ni coup refusé, coup le plus long 4532 ms, profondeur moyenne 5,6. Reste à le refaire sur une machine du labo |
| 2026-12-02 | @DHMPROG | T-06, T-10 | Nuit sur le ladder de la version multithread (build `f2ccafb2`) : 595 parties, 240 victoires, Elo 2060 (21e sur 40) contre 1965 pour `eb3aeeb`. Mais contre les mêmes adversaires l'écart n'est que de 56 points (performance 2030 contre 1974, environ 15 d'incertitude chacune), et les niveaux 2 à 4 du serveur ont pris 17 à 35 points pendant la nuit : il reste 20 à 40 points, à peine plus que le bruit. Le ladder l'a jouée sans multithread (indicateur `multithread: false`), donc le gain des fils n'y est pas mesuré. Aucun dépassement de notre part (les 7 dépassements sont ceux d'eq116), coup le plus long 888 ms pour 1000. Tournoi du ladder (5 s par coup) : 13e sur 32, victoires contre eq100 (2-1) et eq400 (2-0), défaites contre eq200 et eq407. Règle du plan : pas de gain net, on remet `eb3aeeb` |

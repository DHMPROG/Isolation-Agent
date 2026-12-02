# Point de contrôle 1 - Explication du code

Équipe eq307 (GR03) : Amine Dahmane, Eliott Demers-Gagné, Mattias Gasparello.

Ce document sert de support pour présenter et expliquer le code lors du point de contrôle 1 (11 novembre 2026, 1 point).

## 1. Ce qui est demandé

D'après l'énoncé (section « Vérification du programme », page 8) :

> Pour le premier point de contrôle, vous devrez démontrer le bon fonctionnement de votre programme. À ce stade, vous devez avoir implémenté : l'algorithme Minimax, l'élagage alpha-bêta, une fonction d'évaluation statique de base.

| Exigence | Où dans le code | Comment on le prouve |
|---|---|---|
| Algorithme Minimax | [`AlphaBeta.minMax`](client/AlphaBeta.java#L96) | Tests du groupe CP1-09 : coup gagnant trouvé, piège évité à la profondeur 2 |
| Élagage alpha-bêta | [`AlphaBeta.alphaBeta`](client/AlphaBeta.java#L132) | Tests du groupe CP1-10 : même coup que Minimax sur 109 positions, 29 % des positions explorées |
| Fonction d'évaluation statique | [`Evaluator.evaluate`](client/Evaluator.java#L26) | Tests du groupe CP1-08 : positions gagnées, perdues et symétriques |
| Programme fonctionnel | [`Client`](client/Client.java) et le générateur de coups | Parties contre le serveur niveau 1, en rouge et en noir, sans coup refusé |

L'énoncé demande aussi, pour avoir un joueur fonctionnel, un générateur de mouvements ([`MoveGenerator`](client/MoveGenerator.java)) qui ne produit que des coups valides.

## 2. Vue d'ensemble

```
Serveur (BoardGame.exe)
   |  messages 0, 1, 2, 3, 4, 5
   v
Client  --------------------------> Board (suit la partie : coup adverse puis notre coup)
   |
   |  bestMove(board, couleur, 3)
   v
AlphaBeta (Minimax + élagage)
   |                     |
   v                     v
MoveGenerator         Evaluator
(coups valides)       (valeur des feuilles)
   |
   v
Board + Move (plateau, play / undo, notation G1-E3-C12)
```

| Classe | Rôle |
|---|---|
| `Board` | Plateau, position des deux pions, nombre de cases détruites, appliquer et annuler un coup |
| `Move` | Un coup (départ, arrivée, case détruite) et sa conversion avec la notation du serveur |
| `MoveGenerator` | Déplacements possibles, cases destructibles selon la phase, coups complets |
| `Evaluator` | Fonction d'évaluation statique |
| `AlphaBeta` | Minimax et élagage alpha-bêta |
| `Client` | Boucle réseau : lit les messages du serveur, met le plateau à jour, envoie le coup choisi |
| `GameConnection` | Protocole réseau, fourni par le cours (non modifié) |

## 3. Représentation du plateau : `Board`

Fichier : [client/Board.java](client/Board.java)

- **Tableau à une dimension** ([ligne 33](client/Board.java#L33)) : les 144 cases sont rangées dans l'ordre où le serveur les envoie (rangée 12 en premier). La case de colonne `x` et de ligne `y` est à l'indice `y * cols + x`. Une case est donc un simple `int`, ce qui évite de créer des objets à chaque noeud de la recherche.
- **Mêmes valeurs que le serveur** : `0` libre, `1` détruite, `3` pion noir, `5` pion rouge. Le plateau reçu se lit directement, sans conversion.
- **`pawn[2]`** : position de chaque pion (`pawn[RED]`, `pawn[BLACK]`), pour ne pas chercher le pion dans le tableau à chaque fois.
- **`destroyed`** : nombre de cases détruites, qui détermine la phase de jeu.
- **`play` et `undo`** ([lignes 79 à 94](client/Board.java#L79)) : la recherche ne copie jamais le plateau. Elle applique un coup, explore la suite, puis l'annule. `undo` remet le plateau exactement dans son état précédent (case détruite redevenue libre, compteur décrémenté, pion ramené).
- **`toString`** : affiche le plateau à la console comme dans la fenêtre du serveur (`R` rouge, `N` noir, `#` détruite, `.` libre). Utile au débogage, comme le recommande l'énoncé.

Point à expliquer : pourquoi `play`/`undo` plutôt que copier le plateau ? Copier 144 cases à chaque noeud coûte du temps et de la mémoire ; annuler un coup ne touche que 3 cases.

## 4. Les coups : `Move`

Fichier : [client/Move.java](client/Move.java)

- `record Move(int from, int to, int destroy)` : un coup est immuable, et Java génère `equals` et `hashCode` (utile pour comparer des coups dans les tests).
- `parse` lit les trois formats rencontrés : `G1-E3-C12`, `G1E3C12` et `G1 - E3 - C12` (format réellement envoyé par le serveur). Il retourne `null` pour le coup factice `A8-A8` annoncé dans l'énoncé.
- `square` et `name` convertissent entre `"G1"` et un indice. La rangée 1 est en bas du plateau, donc sur la dernière ligne du tableau : `indice = (rows - rangée) * cols + colonne`.

## 5. Générateur de coups : `MoveGenerator`

Fichier : [client/MoveGenerator.java](client/MoveGenerator.java)

Un coup se fait en deux étapes, et le générateur suit ces deux étapes.

**Déplacements** ([`destinations`, ligne 52](client/MoveGenerator.java#L52)) : pour chacune des 8 directions, on avance de 1, 2 puis 3 cases. Dès qu'on rencontre le bord, une case détruite ou le pion adverse, on arrête cette direction (`break`) : le pion ne peut pas sauter par-dessus un obstacle.

**Calcul en (x, y)** ([`step`, ligne 37](client/MoveGenerator.java#L37)) : avec un indice seul, sortir à droite d'une rangée ferait revenir à gauche de la suivante. On calcule donc la colonne et la ligne séparément pour détecter le bord.

**Cases à détruire** ([`targets`, ligne 81](client/MoveGenerator.java#L81)) selon la phase :

| Cases déjà détruites | Distance au pion adverse |
|---|---|
| moins de 10 | 3 ; sinon 2 ; sinon 1 |
| de 10 à 19 | 2 ; sinon 1 |
| 20 ou plus | 1 ou 2, au choix |

La boucle `for (dist = ...; dist >= 1 && out.length == 0; dist--)` fait le repli : on ne passe à la distance inférieure que si aucune case libre n'a été trouvée.

**Coups complets** ([`moves`, ligne 125](client/MoveGenerator.java#L125)) : chaque déplacement combiné avec chaque case destructible. Règle vérifiée contre le serveur (tâche S-05, près de 300 parties) : les cibles se calculent « pion soulevé ». On retire donc temporairement notre pion du plateau pour calculer les cibles une seule fois ; la case de départ peut être détruite, mais pas la case d'arrivée (`target != to`).

Une liste vide signifie que le joueur ne peut pas jouer : il a perdu.

## 6. Fonction d'évaluation : `Evaluator`

Fichier : [client/Evaluator.java](client/Evaluator.java#L26)

```java
int playerMobility   = MoveGenerator.destinations(b, player).length;
int opponentMobility = MoveGenerator.destinations(b, opponent).length;
// les deux bloqués : 0 ; player bloqué : -WIN ; adversaire bloqué : WIN
return playerMobility - opponentMobility;
```

- **Heuristique de mobilité** : nombre de cases où notre pion peut aller, moins le nombre de cases où le pion adverse peut aller. Plus on a de déplacements et moins l'adversaire en a, meilleure est la position. C'est directement lié au but du jeu : isoler l'adversaire.
- **Positions gagnantes et perdantes** (exigence de l'énoncé) : `WIN = 1 000 000` si l'adversaire est bloqué, `-WIN` si nous le sommes. `WIN` est bien plus grand que toute mobilité possible (au plus 24 - 0 = 24), donc une victoire passe toujours avant un simple avantage de mobilité.
- **Statique** : la fonction regarde seulement la position actuelle, sans explorer les coups suivants. C'est la recherche (Minimax) qui regarde plus loin.
- **Toujours du point de vue de `player`** : le même joueur (MAX) est passé pendant toute la recherche, donc pas besoin d'inverser le signe à chaque niveau.

Exemples tirés des tests : position de départ symétrique, 0 pour les deux couleurs ; position test où rouge a 15 déplacements de moins que noir, -15 pour rouge et 15 pour noir.

## 7. Algorithme Minimax

Fichier : [client/AlphaBeta.java](client/AlphaBeta.java#L96), méthode `minMax`

Principe : MAX (nous) choisit le coup qui maximise le score, en supposant que MIN (l'adversaire) répond toujours par le coup qui le minimise.

```java
private static int minMax(Board b, boolean isMax, int player, int depth) {
    int toMove = isMax ? player : 1 - player;
    if (depth == 0 && MoveGenerator.destinations(b, toMove).length > 0)
        return Evaluator.evaluate(b, player);            // feuille : évaluation statique
    List<Move> moves = MoveGenerator.moves(b, toMove);
    if (moves.isEmpty())                                  // le joueur au trait est bloqué : il perd
        return isMax ? -Evaluator.WIN - depth : Evaluator.WIN + depth;
    int best = isMax ? Integer.MIN_VALUE : Integer.MAX_VALUE;
    for (Move m : moves) {
        b.play(m);
        score = minMax(b, !isMax, player, depth - 1);
        b.undo(m);
        best = isMax ? max(best, score) : min(best, score);
    }
    return best;
}
```

Points à expliquer :

- **`isMax`** indique à qui c'est le tour ; **`player`** reste le même pendant toute la recherche (c'est le joueur pour qui on cherche un coup).
- **Profondeur en demi-coups** : profondeur 3 = notre coup, la réponse adverse, puis notre coup suivant.
- **Feuille** : à profondeur 0, on évalue la position. On vérifie seulement les déplacements (`destinations`) et pas tous les coups complets, ce qui rend les feuilles environ 4 fois plus rapides.
- **Fin de partie** : si le joueur au trait n'a aucun coup, il a perdu. On ajoute `depth` au score : une victoire trouvée plus tôt (profondeur restante plus grande) vaut plus, donc l'IA choisit la victoire la plus rapide et, si elle perd, la défaite la plus lente.
- **`try / finally`** autour de `play` / `undo` : le plateau est toujours remis en état, même en cas d'exception. Les tests vérifient que le plateau est intact après chaque recherche.

**Racine** ([`search`, ligne 62](client/AlphaBeta.java#L62)) : commune à Minimax et à alpha-bêta. Elle essaie chaque coup, garde le premier qui a le meilleur score et le retourne. `bestMoveMinimax` l'appelle sans élagage, `bestMove` avec élagage.

## 8. Élagage alpha-bêta

Fichier : [client/AlphaBeta.java](client/AlphaBeta.java#L132), méthode `alphaBeta`

Même parcours que Minimax, avec deux bornes :

- **alpha** : le meilleur score que MAX est déjà sûr d'obtenir ailleurs dans l'arbre ;
- **beta** : le meilleur score (le plus bas) que MIN est déjà sûr d'obtenir ailleurs.

```java
if (isMax) { best = max(best, score); alpha = max(alpha, best); }
else       { best = min(best, score); beta  = min(beta,  best); }
if (beta <= alpha)
    break; // l'autre joueur a déjà mieux ailleurs et ne laissera pas la partie arriver ici
```

**Exemple de coupure** : à la racine, notre premier coup garantit un score de 5 (alpha = 5). Pour notre deuxième coup, la première réponse adverse examinée donne 2. MIN peut donc obtenir au plus 2 avec ce coup (beta = 2), ce qui est pire que les 5 déjà garantis. Il est inutile d'examiner les autres réponses adverses : ce coup ne sera jamais choisi, on coupe.

**À la racine**, le meilleur score trouvé est passé comme alpha aux coups suivants ([ligne 74](client/AlphaBeta.java#L74)), pour couper dès le premier niveau.

**Même résultat que Minimax** : l'élagage ne coupe que des branches qui ne peuvent pas changer le choix. Comme la racine ne remplace le meilleur coup que si le score est strictement supérieur, alpha-bêta choisit exactement le même coup que Minimax, en explorant moins de positions.

**Preuve par les tests** (`java Build.java test --debug`, groupe CP1-10) :

| Mesure | Alpha-bêta | Minimax |
|---|---|---|
| Coup choisi (109 recherches sur des positions de parties aléatoires) | identique | identique |
| Positions explorées | 271 206 | 907 255 |
| Proportion | 29 % | 100 % |
| Temps total | 139 ms | 354 ms |

Le test échoue si l'élagage est désactivé, ce qui montre qu'il est réellement actif. Le compteur `AlphaBeta.nodes` est aussi affiché par le client après chaque coup.

## 9. Intégration dans le client

Fichier : [client/Client.java](client/Client.java)

| Message reçu | Action |
|---|---|
| `0` nouvelle partie | Lit la taille du plateau, le temps par coup et notre couleur |
| `1` on joue rouge | Crée le `Board` à partir du plateau reçu et joue tout de suite (le serveur n'envoie pas de `3 A8-A8`) |
| `2` on joue noir | Crée le `Board` et attend le coup des rouges |
| `3` à nous de jouer | Applique le coup adverse sur le plateau, puis joue notre coup |
| `4` coup invalide | Affiche un message (gestion complète prévue au point de contrôle 2) |
| `5` fin de partie | Affiche le résultat ; la boucle continue, donc les parties s'enchaînent |

[`playBest`](client/Client.java#L116) appelle `AlphaBeta.bestMove(board, couleur, 3)`, envoie le coup en notation `G1-E3-C12`, l'applique au plateau, puis affiche le coup, le temps de recherche, le nombre de positions explorées et le plateau.

Résultats contre le serveur niveau 1 (minuterie de 5 s, profondeur 3, 4 parties) : 1 victoire et 1 défaite dans chaque couleur, aucun coup refusé par le serveur, 25 ms par coup en moyenne et 142 ms au plus.

## 10. Démonstration

Scénario (aussi dans le README, section « Démonstration du point de contrôle 1 ») :

1. `java Build.java test --debug` : montrer les groupes CP1-08 (évaluation), CP1-09 (Minimax) et CP1-10 (alpha-bêta). Tous les tests passent (95 vérifications en moins d'une seconde).
2. Dans `BoardGame.exe` : rouge sur `Réseau`, noir sur `Ordinateur` niveau 1, puis `Start`.
3. `java -jar Client-eq307.jar` : après chaque coup, le client affiche le coup, le temps, le nombre de noeuds et le plateau, identique à la fenêtre du serveur.
4. Recommencer avec le client en noir.

## 11. Questions probables et réponses

**Pourquoi la fonction d'évaluation reconnaît-elle les positions gagnantes ?**
Un joueur sans déplacement possible a perdu. Si `destinations` de l'adversaire est vide, on retourne `WIN` ; si le nôtre est vide, `-WIN`.

**Comment savez-vous que l'élagage fonctionne vraiment ?**
Le test compare alpha-bêta à Minimax sur 109 positions : même coup à chaque fois, et seulement 29 % des positions explorées. Si on enlève le `break`, le test échoue.

**Pourquoi `WIN + depth` ?**
Pour préférer la victoire la plus rapide : une victoire trouvée avec plus de profondeur restante est plus proche de la racine, donc vaut plus. Sans ça, l'IA pourrait tourner en rond devant une victoire certaine.

**Pourquoi ne pas copier le plateau à chaque noeud ?**
`play` / `undo` modifient seulement 3 cases. Copier 144 cases à chaque noeud serait plus lent et créerait beaucoup d'objets.

**Que se passe-t-il si notre IA n'a aucun coup ?**
`bestMove` retourne `null` et le client n'envoie rien : le serveur annonce la fin de la partie.

**Comment le générateur garantit-il des coups valides ?**
Il suit les règles de l'énoncé et les cas ambigus ont été vérifiés contre le serveur (tâche S-05) : près de 300 parties où tous les coups produits ont été acceptés. Les tests vérifient aussi plus d'un million de coups générés dans des parties aléatoires.

**Pourquoi une profondeur fixe de 3 ?**
C'est suffisant pour le point de contrôle 1 et très rapide (142 ms au plus par coup). À la profondeur 4, certains coups prennent plusieurs secondes. La gestion du temps vient au point de contrôle 2.

## 12. Limites actuelles et suite (point de contrôle 2)

Ces éléments ne sont pas demandés au point de contrôle 1 et sont planifiés dans la [feuille de route](ROADMAP.md#phase-2---point-de-contrôle-2) :

- profondeur fixe, sans tenir compte du temps alloué (CP2-01) ; approfondissement itératif (CP2-02) ;
- le coup adverse n'est pas encore vérifié avant d'être appliqué (CP2-03) ;
- le message `4` (coup refusé) est seulement affiché (CP2-04) ;
- une erreur de lecture arrête le client au lieu de passer à la partie suivante (CP2-05).

## 13. Répartition du travail

| Membre | Contribution au point de contrôle 1 |
|---|---|
| Amine Dahmane (@DHMPROG) | `Board`, `Move`, `MoveGenerator` et leurs tests (CP1-01 à CP1-07), intégration dans `Client` et affichage console (CP1-11, CP1-12), revues de CP1-08 à CP1-10, préparation de la démonstration (CP1-13) |
| Eliott Demers-Gagné (@PeetaBread) | Fonction d'évaluation et ses tests (CP1-08) |
| Mattias Gasparello (@SillyBiIIy) | Minimax (CP1-09) et élagage alpha-bêta (CP1-10), avec leurs tests |

Le détail se trouve dans le journal des contributions de [ROADMAP.md](ROADMAP.md#journal-des-contributions).

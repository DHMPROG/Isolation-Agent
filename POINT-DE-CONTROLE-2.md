# Point de contrôle 2 - Explication du code

Équipe eq307 (GR03) : Amine Dahmane, Eliott Demers-Gagné, Mattias Gasparello.

Ce document sert de support pour présenter et expliquer le code lors du point de contrôle 2 (25 novembre 2026, 2 points). Il complète [POINT-DE-CONTROLE-1.md](POINT-DE-CONTROLE-1.md), qui explique déjà `Board`, `Move`, `MoveGenerator`, `Evaluator`, Minimax et l'élagage alpha-bêta.

## 1. Ce qui est demandé

Le programme est testé en rouge et en noir contre le serveur niveau 1. Il doit respecter le temps alloué pour chaque coup (sinon les points peuvent être perdus) et jouer plusieurs parties consécutives sans être redémarré.

| Exigence | Où dans le code | Comment on le prouve |
|---|---|---|
| Respect du temps par coup | [`Client.searchTime`](client/Client.java#L31), [`AlphaBeta.bestMoveUntil`](client/AlphaBeta.java#L75) | Tests CP2-01/CP2-02 ; coup le plus long 4 510 ms sur 5 000 contre le niveau 1 |
| Jouer en rouge et en noir | [`Client.main`](client/Client.java#L73), messages 1 et 2 | 31 victoires sur 32 contre le niveau 1, dans les deux couleurs (CP2-06) |
| Parties consécutives sans redémarrage | Boucle de [`Client.main`](client/Client.java#L51) et son `try / catch` | Séries en mode batch : 10 + 10 parties à 1 s, 5 + 5 à 5 s, sur la même connexion |
| Vérifier le coup adverse | [`Client.playOpponentMove`](client/Client.java#L148) | Tests CP2-03 |
| Réagir à un coup refusé (message 4) | [`Client.main`, case `INVALID_MOVE`](client/Client.java#L98) | Faux serveur : nouveau coup valide 13 ms après le message 4 |

## 2. Ce qui a changé depuis le point de contrôle 1

```
Serveur (BoardGame.exe)
   |  0 : taille, temps par coup, couleur
   |  1 / 2 : plateau initial         3 : coup adverse
   |  4 : notre coup refusé           5 : fin de partie
   v
Client
   |  received = System.nanoTime()   (dès la lecture du message)
   |  échéance = received + searchTime(temps du message 0)
   v
AlphaBeta.bestMoveUntil(board, couleur, échéance)
   |  profondeur 1, 2, 3, ... jusqu'à l'échéance
   |  table de transposition (T-04), ordonnancement des coups (T-01)
   v
MoveGenerator + Evaluator (inchangés depuis le CP1, sauf une correction de l'évaluation)
```

| Avant (CP1) | Maintenant (CP2) |
|---|---|
| Profondeur fixe de 3 | Approfondissement itératif borné par le temps reçu du serveur |
| Coup adverse appliqué sans vérification | Coup adverse vérifié avec le générateur de coups |
| Message 4 seulement affiché | Notre coup est annulé et un autre est envoyé aussitôt |
| Une erreur de lecture arrête le client | Le message fautif est ignoré, les parties suivantes continuent |

## 3. Gestion du temps (CP2-01)

Fichier : [client/Client.java](client/Client.java#L31)

```java
static long searchTime(int maxMoveTime) {
    return Math.max(20, maxMoveTime - Math.max(150, maxMoveTime / 10)) * 1_000_000L;
}
```

- **Le temps vient du serveur** : il est lu dans le message 0, au début de chaque partie. Rien n'est codé en dur, donc le client fonctionne avec n'importe quelle limite.
- **Réserve de sécurité** : 10 % du temps permis, et au moins 150 ms. Elle couvre l'envoi du coup, le ramasse-miettes de Java et l'écart entre notre horloge et celle du serveur.

| Temps du serveur | Temps de recherche |
|---|---|
| 5 000 ms | 4 500 ms |
| 1 000 ms | 850 ms |
| 100 ms | 20 ms (minimum) |

- **Le chronomètre part à la réception du message** ([ligne 53](client/Client.java#L53)) : `received` est pris juste après `readMessage()`, avant de lire le plateau ou d'appliquer le coup adverse. Ce temps-là compte aussi pour le serveur.
- **`System.nanoTime()`** et non `currentTimeMillis()` : c'est une horloge monotone, qui ne recule pas si l'heure du système change.

## 4. Approfondissement itératif (CP2-02)

Fichier : [client/AlphaBeta.java](client/AlphaBeta.java#L75), méthode `bestMoveUntil`

```java
Move best = moves.get(0);                 // coup de secours
for (int depth = 1; depth <= Math.max(1, free); depth++) {
    moves.remove(best);
    moves.add(0, best);                   // meilleur coup précédent exploré en premier
    best = root(b, player, depth, moves, true);
    depthReached = depth;
    if (Math.abs(value) > Evaluator.WIN)
        break;                            // victoire ou défaite forcée trouvée
}
// catch (Timeout) : on garde le coup de la dernière profondeur complète
```

Points à expliquer :

- **Principe** : alpha-bêta à la profondeur 1, puis 2, puis 3, et ainsi de suite tant qu'il reste du temps. On ne sait pas d'avance quelle profondeur tient dans le temps permis : elle dépend du nombre de coups possibles, qui change pendant la partie : la profondeur est faible au début et augmente beaucoup en fin de partie.
- **Toujours un coup à envoyer** : `best` vaut d'abord le premier coup valide. Même si la profondeur 1 n'a pas le temps de finir, le client envoie un coup valide (testé avec une échéance déjà passée).
- **Itération interrompue abandonnée** : une recherche à moitié faite n'a pas regardé tous les coups, son résultat n'est pas fiable. On garde le coup de la dernière profondeur complète.
- **Meilleur coup d'abord** : chaque itération commence par le meilleur coup de la précédente. Alpha-bêta coupe davantage quand le bon coup est essayé tôt, donc les itérations précédentes coûtent peu.
- **Arrêt avant l'échéance** :
  - si une fin de partie forcée est trouvée (`|value| > WIN`), chercher plus loin ne changera rien ;
  - la profondeur ne dépasse pas le nombre de cases libres (`free`) : chaque demi-coup détruit une case, la partie ne peut pas durer plus longtemps.

**Comment la recherche s'interrompt** ([ligne 223](client/AlphaBeta.java#L223)) :

```java
if ((++nodes & 255) == 0 && System.nanoTime() - deadline > 0)
    throw TIMEOUT;
```

- L'horloge est consultée une fois toutes les 256 positions : assez souvent pour s'arrêter à environ 1 ms près, sans ralentir la recherche.
- `System.nanoTime() - deadline > 0` plutôt que `nanoTime() > deadline` : la comparaison reste juste même si le compteur déborde.
- **`Timeout`** ([ligne 36](client/AlphaBeta.java#L36)) est une exception sans trace de pile (`super(null, null, false, false)`), créée une seule fois. Elle remonte toute la récursion d'un coup, sans avoir à vérifier un drapeau à chaque niveau.
- **Le plateau reste intact** : chaque `play` est suivi d'un `undo` dans un `finally`, donc l'exception annule tous les coups en remontant. Les tests vérifient le plateau après chaque interruption.

## 5. Vérification du coup adverse (CP2-03)

Fichier : [client/Client.java](client/Client.java#L148), méthode `playOpponentMove`

```java
Move m = Move.parse(data, board);         // "G1 - E3 - C12" ; exception si illisible
if (m == null) return true;               // coup factice A8-A8
boolean valid = MoveGenerator.moves(board, opponent).contains(m);
if (valid || m.from() == board.pawn[opponent])
    board.play(m);                        // le serveur fait foi
return valid;
```

- Le coup reçu est comparé à la liste de tous les coups valides de l'adversaire, produite par le même générateur que pour nos coups. `Move` est un `record`, donc `contains` compare départ, arrivée et case détruite.
- **Le serveur est l'arbitre** : un coup qu'il a accepté mais que nos règles refusent est signalé à la console ([ligne 93](client/Client.java#L93)), puis appliqué quand même s'il part bien du pion adverse. Notre plateau reste ainsi celui du serveur, et le client continue à jouer.
- Un coup qui ne part pas du pion adverse ne peut pas être appliqué : le plateau ne change pas.
- Un coup illisible (texte invalide, case hors du plateau) lève `IllegalArgumentException`, attrapée par la boucle du client (section 7).

## 6. Coup refusé et fin de partie (CP2-04)

Fichier : [client/Client.java](client/Client.java#L98), travail d'Eliott

```java
case GameConnection.INVALID_MOVE:
    board.undo(lastMove);                 // le serveur n'a pas appliqué notre coup
    refused.add(lastMove);
    List<Move> moves = MoveGenerator.moves(board, game.getSide());
    moves.removeAll(refused);             // jamais deux fois le même coup refusé
    lastMove = moves.get(0);
    connection.sendMove(lastMove.notation(board));
    board.play(lastMove);
```

- **Annuler d'abord** : notre plateau avait déjà appliqué le coup refusé. `undo` le remet dans l'état du serveur.
- **Le premier coup valide, pas le meilleur** : relancer une recherche complète risquerait de dépasser le temps. Le nouveau coup part en 13 ms environ.
- **`refused`** garde les coups refusés pendant ce tour, pour ne jamais renvoyer le même. La liste est vidée à chaque nouveau coup (`playBest`) et à chaque fin de partie.
- En pratique, le serveur n'a jamais refusé un de nos coups (S-05, CP2-06) : ce code est un filet de sécurité.

**Message 5** ([ligne 114](client/Client.java#L114)) : le résultat est affiché, `lastMove` et `refused` sont remis à zéro, et la boucle continue d'attendre la partie suivante.

## 7. Parties consécutives sans redémarrage (CP2-05)

Fichier : [client/Client.java](client/Client.java#L51)

- **Une seule boucle** `while (true)` lit les messages jusqu'à la fermeture de la connexion. Un message 5 ne la quitte pas.
- **Rien ne survit d'une partie à l'autre** : le `Board` est recréé à chaque message 1 ou 2, la taille et le temps sont relus à chaque message 0.
- **Un message fautif ne fait pas tout planter** ([ligne 61](client/Client.java#L61)) : chaque message est traité dans un `try / catch (IOException | RuntimeException)`. Au pire, on perd la partie en cours ; la suivante démarre normalement.
- **La table de transposition est gardée** entre les coups et entre les parties : une même position a toujours la même valeur, donc ses entrées restent justes.

## 8. Améliorations en plus (préparation du tournoi)

Ces éléments ne sont pas exigés au CP2, mais ils sont dans le code et aident à aller plus profond dans le même temps.

**Table de transposition avec hachage de Zobrist (T-04)** ([ligne 230](client/AlphaBeta.java#L230)) :

- Une même position peut être atteinte par plusieurs ordres de coups. La table retient le résultat déjà calculé pour ne pas refaire la recherche.
- `Board.hash` ([ligne 46](client/Board.java#L46)) : un nombre au hasard par case et par contenu, combinés par ou exclusif. `play` et `undo` le mettent à jour en quelques opérations.
- Chaque entrée garde la profondeur, la valeur, la sorte de valeur (exacte, borne inférieure après une coupure beta, borne supérieure) et le meilleur coup, essayé en premier la fois suivante.
- Résultat : profondeur 4 au lieu de 3 en 300 ms au départ ; 68 victoires sur 120 contre la version sans table.

**Ordonnancement des coups (T-01, Mattias, en cours)** ([ligne 247](client/AlphaBeta.java#L247), [`orderMoves`](client/AlphaBeta.java#L348)) :

- Aux noeuds où il reste au moins 3 demi-coups, les coups sont triés selon l'évaluation statique de la position obtenue : les meilleurs pour MAX d'abord aux noeuds MAX, les meilleurs pour MIN d'abord aux noeuds MIN. Plus le bon coup est essayé tôt, plus alpha-bêta coupe.
- Le coup de la table de transposition reste placé en premier, après le tri.

**Arbitre local (T-07)** : `java Build.java arena` fait jouer deux versions de notre client l'une contre l'autre, avec le même protocole que le serveur, pour vérifier qu'une modification améliore vraiment le jeu.

## 9. Démonstration

1. `java Build.java test --debug` : montrer les groupes CP2-01/CP2-02 (temps), T-04 (table) et CP2-03 (coup adverse).
2. `java Build.java jar` pour regénérer `Client-eq307.jar` depuis la version présentée.
3. Dans `BoardGame.exe` : rouge sur `Réseau`, noir sur `Ordinateur` niveau 1, temps par coup de 5 s, puis `Start`.
4. `java -jar Client-eq307.jar` : après chaque coup, le client affiche le coup, le temps pris, la profondeur atteinte, le nombre de noeuds et le plateau. Montrer que le temps reste sous 5 000 ms et que la profondeur augmente en fin de partie.
5. Sans redémarrer le client, lancer une deuxième partie avec le client en noir.

Résultats contre le niveau 1, à 5 s par coup :

| Date | Version | Rouge | Noir | Coup le plus long | Profondeur moyenne |
|---|---|---|---|---|---|
| 21 novembre (CP2-06) | Avant T-01 | 4 victoires sur 5 | 5 sur 5 | 4 510 ms | - |
| 25 novembre (CP2-08) | Version présentée, avec T-01 | 5 sur 5 | 5 sur 5 | 4 509 ms | 4,8 en rouge, 4,9 en noir (jusqu'à 8 en fin de partie) |

Le 21 novembre, une série à 1 s par coup a aussi donné 10 victoires sur 10 dans chaque couleur. Aucune série n'a eu de dépassement de temps, de coup refusé ou de coup adverse jugé invalide. Chaque série de 5 parties a été jouée par un seul client, sans redémarrage.

## 10. Points réglés avant la démo (25 novembre)

1. **CP2-03** : le commit `504565b` faisait arrêter de jouer le client pour le reste de la partie quand nos règles refusaient un coup adverse, et un test échouait. L'ancien comportement est rétabli : le coup est signalé, puis appliqué s'il part du pion adverse, car le serveur fait foi. Le garde-fou de Mattias pour un message 3 reçu sans plateau est conservé. Les 115 vérifications passent.
2. **Le `.jar`** a été regénéré depuis cette version (25 novembre, 13 h 39).
3. **Série finale (CP2-08)** : 5 parties par couleur à 5 s contre le niveau 1 avec ce `.jar`, 10 victoires sur 10 (section 9).

Il reste à valider le `.jar` sur une machine du laboratoire (CP2-07) et à faire le tag et la release `cp2` (CP2-09).

## 11. Questions probables et réponses

**Comment garantissez-vous de ne jamais dépasser le temps ?**
L'échéance est calculée dès la réception du message, avec une réserve de 10 % (au moins 150 ms). La recherche vérifie l'horloge toutes les 256 positions et s'arrête dès que l'échéance est passée, à environ 1 ms près. Le coup le plus long observé est 4 510 ms sur 5 000.

**Pourquoi l'approfondissement itératif, si on refait les mêmes recherches à chaque profondeur ?**
Chaque profondeur coûte beaucoup plus que toutes les précédentes réunies (le nombre de positions est multiplié par le nombre de coups à chaque niveau). Refaire les petites profondeurs coûte donc peu, et elles donnent un bon ordre des coups qui rend la profondeur suivante plus rapide.

**Que se passe-t-il quand le temps est écoulé au milieu d'une profondeur ?**
L'exception `Timeout` remonte la récursion, chaque `finally` annule son coup, et on retourne le meilleur coup de la dernière profondeur complète. Le plateau est exactement dans son état initial.

**Pourquoi une exception plutôt qu'un drapeau ?**
Avec un drapeau, chaque niveau de la récursion devrait le vérifier après chaque appel. L'exception remonte directement jusqu'à `bestMoveUntil`. Elle est créée une seule fois et sans trace de pile, donc elle ne coûte presque rien.

**Pourquoi vérifier le coup adverse si le serveur le fait déjà ?**
L'énoncé le demande, et cela détecte un plateau désynchronisé : si notre plateau ne correspond plus à celui du serveur, tous nos coups suivants risquent d'être refusés.

**Comment le client enchaîne-t-il les parties ?**
La boucle ne s'arrête qu'à la fermeture de la connexion. Chaque message 0 relit la taille et le temps, chaque message 1 ou 2 recrée le plateau. Une erreur dans un message est attrapée et n'affecte que la partie en cours.

**Pourquoi le message 4 envoie-t-il le premier coup valide et pas le meilleur ?**
Une recherche complète risquerait de dépasser le temps restant. Le serveur n'a jamais refusé un de nos coups ; c'est un filet de sécurité.

**Pourquoi la table de transposition ne fausse-t-elle pas le résultat ?**
Une valeur n'est réutilisée que si elle a été calculée avec au moins autant de profondeur restante, et que sa sorte (exacte ou borne) permet de conclure avec les alpha et beta actuels. Les tests du CP1 vérifient toujours qu'alpha-bêta, avec la table, choisit le même coup que Minimax.

## 12. Répartition du travail

| Membre | Contribution au point de contrôle 2 |
|---|---|
| Amine Dahmane (@DHMPROG) | Gestion du temps et approfondissement itératif (CP2-01, CP2-02), vérification du coup adverse (CP2-03), robustesse entre les parties (CP2-05), séries contre le niveau 1 (CP2-06), table de transposition (T-04), arbitre local (T-07), essais d'évaluation (T-02, T-03) |
| Eliott Demers-Gagné (@PeetaBread) | Messages 4 et 5 : annulation du coup refusé et nouveau coup (CP2-04) |
| Mattias Gasparello (@SillyBiIIy) | Ordonnancement des coups (T-01, en cours), garde-fou pour un coup adverse reçu sans plateau (CP2-03) |

Le détail se trouve dans le journal des contributions de [ROADMAP.md](ROADMAP.md#journal-des-contributions).

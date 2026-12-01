# Revue et audit du 25 novembre 2026

Branche `point-de-controle-2-et-tournoi`, commit `504565b`. Ce rapport ne change aucun code : chaque correctif attend le feu vert.

Les numéros se suivent dans tout le fichier, pour pouvoir dire par exemple « corrige 1 et 5 ».

**Urgent pour la démo du CP2 (aujourd'hui) :** le `Client-eq307.jar` à la racine (généré aujourd'hui à 13 h 39) contient déjà le code du commit `504565b`, donc le problème 1. Il faut le régénérer une fois le problème 1 corrigé.

Comment les constats ont été vérifiés, sans rien écrire dans le dépôt (compilation dans un dossier temporaire) :

- tests lancés sur `504565b` : 1 échec sur 115 vérifications ;
- même recherche mesurée avant (`3ad1cc4`) et après (`504565b`) le tri des coups, sur 48 positions tirées de parties au hasard ;
- faux serveur qui envoie au client une ligne qui ne commence pas par un nombre.

---

## Partie 1 - Revue du dernier commit (`504565b`, « CP2-03 et T-01 »)

**Ce que fait ce commit :** il ajoute un tri des coups dans alpha-bêta (T-01) : aux noeuds où il reste au moins 3 demi-coups, chaque coup est joué, la position obtenue est évaluée, puis les coups sont triés du meilleur au pire. Il change aussi la façon de traiter un coup adverse que nos règles refusent (CP2-03) : au lieu de l'appliquer quand même, le client abandonne la partie en cours.

Charge supposée : un seul client, une partie à la fois, de 1 à 5 secondes par coup, beaucoup de parties de suite sur la même connexion (démo, tournoi).

### À corriger absolument

1. **Un coup adverse que nos règles refusent nous fait perdre la partie au temps** (`client/Client.java:L86-102`, `client/Client.java:L154-167`)
   - **Ce que c'est :** à chaque message 3, le client vérifie le coup adverse (CP2-03), l'applique à son plateau, puis joue son propre coup.
   - **Problème :** depuis ce commit, un coup refusé par nos règles n'est plus appliqué, le plateau passe à `null` et le client sort sans envoyer de coup. Mais le serveur, lui, a accepté ce coup et attend le nôtre : on perd la partie par TIMEOUT. Avant, le coup était appliqué s'il déplaçait bien le pion adverse (le serveur fait foi), et la partie continuait. Le test CP2-03 « destruction illégale détectée, coup appliqué comme le serveur l'a fait » échoue maintenant. La javadoc de `playOpponentMove`, le README (section Protocole, « Coup adverse invalide ») et le journal du 24 novembre décrivent encore l'ancien comportement.
   - **Correctif :** remettre `client/Client.java` tel qu'il était dans `3ad1cc4` : `git checkout 3ad1cc4 -- client/Client.java`. La partie T-01 du commit (dans `AlphaBeta.java`) n'est pas touchée. Cela retire environ 16 lignes, dont le code mis en commentaire. La garde `board == null` part aussi : sans elle, l'erreur est déjà attrapée et affichée (« Message ignoré »), avec le même résultat.
   - **Si on ne le fait pas :** la moindre différence entre nos règles et celles du serveur coûte la partie entière, à la démo comme au tournoi. Et CONTRIBUTING (section 4, Pull requests) interdit de fusionner tant qu'un test échoue.

### À corriger

2. **Aucun test ne passe par le nouveau tri des coups** (`test/Tests.java:L553`)
   - **Ce que c'est :** les tests « même coup que Minimax » et « piège évité » comparent le coup choisi par alpha-bêta à celui de Minimax, jusqu'à la profondeur 3.
   - **Problème :** la racine appelle `alphaBeta` avec la profondeur moins 1, donc 2 au plus. Le tri ne s'active qu'à partir de 3 : il ne tourne dans aucun de ces tests. Si un jour le tri abîme le plateau ou change le coup choisi, aucun test ne le dit clairement.
   - **Correctif :** dans la boucle du piège, `depth <= 3` devient `depth <= 4`. Déjà vérifié : à la profondeur 4, alpha-bêta (22 noeuds) et Minimax (54 noeuds) choisissent tous les deux D2-C1-A3, en quelques millisecondes. Un seul caractère change.
   - **Si on ne le fait pas :** une erreur dans le tri ne se verrait qu'en perdant des parties.

3. **Le tri des coups n'a pas été validé avec l'arbitre local, comme l'exige la ROADMAP** (`client/AlphaBeta.java:L247-248`)
   - **Ce que c'est :** la ROADMAP (phase 3) exige que chaque amélioration de l'IA soit validée avec la procédure T-07 avant d'être gardée.
   - **Problème :** aucune ligne n'a été ajoutée au tableau « Comparer deux versions de l'IA » du README. Mesuré aujourd'hui : à profondeur 4 fixe, le tri divise le travail par 3 environ (116 M de noeuds et 44,5 s sans le tri, 36 M de noeuds et 15,6 s avec). Mais en 500 ms par coup, la profondeur moyenne atteinte ne passe que de 4,10 à 4,17 : chaque demi-coup de plus coûte de 10 à 30 fois plus de travail, donc un gain de 3 ne suffit presque jamais à finir une profondeur de plus. On ne sait donc pas si le tri fait gagner plus de parties.
   - **Correctif :** lancer `java Build.java arena nouveau.jar ref.jar 100 400` (nouveau = avec le tri, ref = `3ad1cc4`), puis ajouter la ligne au tableau du README. Aucun changement de code.
   - **Si on ne le fait pas :** l'équipe garde un changement dont l'effet sur les victoires est inconnu, ce qui est justement ce que T-07 devait éviter.

4. **Javadoc vide, commentaire en anglais et ancien code gardé en commentaire** (`client/AlphaBeta.java:L247`, `client/AlphaBeta.java:L342-347`, `client/Client.java:L99-100`, `client/Client.java:L160-162`)
   - **Ce que c'est :** des restes de travail laissés dans le commit.
   - **Problème :** la javadoc de `orderMoves` est vide (`/** */`). Le commentaire « MODIFICATION CAN BE MADE » est en anglais, alors que CONTRIBUTING demande le français, et il ne dit pas pourquoi le seuil est 3. L'ancien code de `Client` est gardé en commentaire, alors que git le conserve déjà.
   - **Correctif :** le code en commentaire de `Client` disparaît avec le correctif 1. Dans `AlphaBeta`, retirer les deux lignes vides en trop et remplacer la javadoc vide et le commentaire par une phrase en français : pourquoi trier (la coupure arrive plus tôt quand le meilleur coup est essayé en premier) et pourquoi seulement à partir de 3 (la raison est à donner par l'auteur du tri).
   - **Si on ne le fait pas :** le relecteur de la pull request bloquera dessus, et le rapport final cite une méthode que personne ne peut expliquer.

**Verdict :** corriger 1 avant la démo d'aujourd'hui, puis régénérer le .jar. Ensuite 2, 3 et 4.

**Lean :** environ -19 lignes possibles (correctifs 1 et 4).

**Pas vérifié :** la série de 100 parties avec l'arbitre (correctif 3) et une partie contre le vrai serveur `BoardGame.exe`.

---

## Partie 2 - Audit du dépôt

**Ce que fait le dépôt :** c'est le client Java du jeu Isolation modifié (laboratoire LOG200). Il se connecte en TCP au serveur du cours, suit la partie sur un `Board`, et choisit ses coups avec alpha-bêta, l'approfondissement itératif et une table de transposition, dans le temps envoyé par le serveur. Il contient aussi `Build.java` (compiler, tester, générer le .jar), des tests sans bibliothèque externe, un arbitre local (`test/Arena.java`) et une démo (`test/Demo.java`).

Charge supposée : la même que plus haut. Il n'y a ni utilisateurs multiples, ni base de données, ni données stockées : les risques sont de perdre une partie (temps dépassé, client arrêté), pas de perdre des données.

Le moteur est sain : génération des coups vérifiée contre le serveur sur près de 300 parties, `play` et `undo` testés sur des parties complètes, alpha-bêta comparé à Minimax, temps de recherche borné et testé. Le problème le plus grave du dépôt est le 1, plus haut. Voici les autres.

### À corriger

5. **Une ligne du serveur qui ne commence pas par un nombre arrête le client** (`client/Client.java:L52`, `client/GameConnection.java:L88-95`)
   - **Ce que c'est :** la boucle principale lit chaque message avec `readMessage`, qui lève une `IOException` si le code de commande n'est pas un nombre.
   - **Problème :** cet appel se trouve hors du `try` intérieur (L61), qui protège le reste de la boucle. L'erreur remonte donc au `catch` de la L138, qui affiche « Erreur réseau » et termine le programme. Vérifié avec un faux serveur : après `0 2 12 12 1000 0` puis `OK`, le client affiche « Erreur réseau : Invalid server message: OK » et s'arrête. Une ligne vide fait la même chose. Le README promet l'inverse (« Message illisible ou inattendu : il est ignoré et n'arrête jamais le client ») : le correctif CP2-05 du 21 novembre ne couvre que les messages dont la commande est un nombre.
   - **Correctif :** dans `Client`, entourer seulement la lecture d'un `try` qui ignore ce cas précis et passe au message suivant. Une vraie panne réseau arrête toujours le client, comme avant, et `GameConnection` (fourni par le cours) ne change pas. Environ 7 lignes :
     ```java
     GameConnection.Message message;
     try {
         message = connection.readMessage();
     } catch (IOException e) {
         if (!(e.getCause() instanceof NumberFormatException)) throw e; // vraie panne réseau
         System.out.println("Message ignoré : " + e.getMessage());
         continue;
     }
     ```
   - **Si on ne le fait pas :** rien ne montre que le serveur du cours envoie de telles lignes, donc le risque est faible. Mais s'il le fait une seule fois au tournoi, le client ne joue plus aucune partie, alors que l'énoncé exige de jouer plusieurs parties sans redémarrer.

6. **La reprise après un coup refusé (message 4, CP2-04) n'a aucun test automatique** (`client/Client.java:L104-118`)
   - **Ce que c'est :** sur un message 4, le client annule son coup, retire les coups déjà refusés et envoie le premier coup valide qui reste.
   - **Problème :** cette logique se trouve dans `main`, que `Tests.java` ne peut pas appeler. Elle n'a été vérifiée qu'une fois, à la main, avec un faux serveur (journal du 24 novembre). Le commit `504565b` a modifié le bloc juste à côté sans qu'aucun test ne puisse voir un effet ici.
   - **Correctif :** après la démo, sortir ces lignes dans une méthode `static Move replacement(Board board, int side)` (annule `lastMove`, l'ajoute aux refusés, rend le coup suivant ou `null`), comme `playOpponentMove` l'est déjà. Puis ajouter un test dans le groupe CP2-04 : jouer un coup, appeler `replacement`, vérifier que le plateau est revenu en arrière et que le nouveau coup n'est jamais un coup refusé. Environ 10 lignes de code et 8 de test.
   - **Si on ne le fait pas :** un changement dans ce bloc peut casser la reprise sans que personne ne le voie avant une partie perdue contre le serveur.

**Verdict :** le moteur et l'IA sont sains. Corriger d'abord le 1 (régression du dernier commit, démo aujourd'hui), puis le 5 (client arrêté par une ligne illisible). Le 6 peut attendre après la démo.

**Lean :** rien à supprimer en dehors du dernier commit (voir 1 et 4). Le dépôt n'a aucune dépendance externe.

**Pas vérifié :** l'énoncé `isolation.pdf` (pas d'outil pour lire le PDF ici : je me suis fié au résumé du README). Le comportement du vrai serveur avec une ligne vide ou un temps par coup de 0 : dans ce cas, `Client.searchTime` donne 20 ms, alors que `Demo` traite 0 comme « pas de limite ». Le .jar sur une machine du laboratoire en Java 17 (CP2-07). Les gabarits `.github/` et `Demo.java` contre le serveur.

---

## Suivi du 30 novembre 2026

Les 6 correctifs sont appliqués (pas encore commités). 118 vérifications passent (115 avant, plus le piège à la profondeur 4 et la reprise après un message 4).

| # | Fait |
|---|---|
| 1 | `Client.java` : le coup adverse refusé par nos règles est appliqué s'il part du pion adverse, la partie continue. La garde `board == null` et le code en commentaire sont retirés. Le `Client-eq307.jar` du 25 novembre contenait déjà ce comportement (vérifié dans le `.jar` : aucune trace de « Arrêt de la partie »). |
| 2 | `Tests.java` : le test du piège va jusqu'à la profondeur 4, où le tri des coups tourne. Alpha-bêta trouve toujours D2-C1-A3. |
| 3 | Série de l'arbitre lancée : version avec le tri contre `3ad1cc4`, 100 parties à 400 ms. Résultat dans le README, tableau « Comparer deux versions de l'IA ». |
| 4 | `AlphaBeta.java` : javadoc de `orderMoves` écrite, commentaire en français sur le seuil, lignes vides retirées. Mesure du seuil, profondeur 4 fixe sur 32 positions de parties au hasard : sans tri 79 M de noeuds en 21,2 s ; seuil 3 : 24 M en 7,3 s ; seuil 2 : 9 M en 4,0 s. Le choix du seuil passe à PLAN-TOURNOI.md (A2). |
| 5 | `Client.java` : une ligne qui ne commence pas par un nombre est ignorée (« Message ignoré ») ; une vraie panne réseau arrête toujours le client. Vérifié avec un faux serveur : `OK` puis une ligne vide sont ignorés, puis le client joue son coup normalement. |
| 6 | `Client.replacement(Board, int)` contient la reprise après un message 4 ; nouveau groupe de tests CP2-04 : trois refus de suite, le plateau revient chaque fois en arrière et aucun coup refusé n'est renvoyé. |

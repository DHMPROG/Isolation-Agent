# Plan pour le tournoi

Tournoi : **mercredi 2 décembre 2026**, à la dernière séance. Rapport : 7 décembre.

Barème visé : battre le serveur au niveau 2 (2 points), au niveau 3 (bonus de 2 points) et performance au tournoi (4 points). Selon l'énoncé : 5 secondes par coup au tournoi, mais le programme doit fonctionner avec n'importe quel temps ; il sera évalué au tournoi et contre le programme de démonstration (niveau 2), « selon le même principe que pour le deuxième point de contrôle », donc en rouge et en noir.

Règle de l'équipe (ROADMAP, phase 3) : une modification de l'IA n'est gardée que si elle gagne au moins 60 parties sur 100 contre la version précédente avec l'arbitre local (`java Build.java arena nouveau.jar ref.jar 100 400`, environ 25 minutes). Plusieurs séries peuvent tourner en même temps sur un ordinateur à 10 coeurs.

## 1. Où on en est (30 novembre au soir)

- Revue et audit du 25 novembre : les 6 correctifs sont appliqués et poussés (commit `19ddb85`, voir la section Suivi de REVUE-ET-AUDIT.md).
- IA actuelle : alpha-bêta, approfondissement itératif, table de transposition, tri des coups (T-01) aux noeuds où il reste au moins 3 demi-coups, évaluation par différence de mobilité. Profondeur moyenne 4,8 à 4,9 en 5 s.
- Testée seulement contre le niveau 1 (10 victoires sur 10 le 25 novembre). **Jamais mesurée contre les niveaux 2 et 3, ni contre les autres équipes.**

## 2. Mesures et résultats du 30 novembre au soir

| # | Mesure | Résultat |
|---|---|---|
| M1 | Tri des coups (T-01) contre la version sans tri, arbitre 100 parties à 400 ms | 55 victoires : pas mesurable, gardé (3 fois moins de positions à profondeur fixe) |
| M2 | Seuil du tri à 2 au lieu de 3 | 50 victoires : aucune différence, seuil 3 gardé |
| M3 | Version `a39155f` contre les niveaux 2 et 3, 5 parties par cas, 5 s par coup | Niveau 2 : 10 sur 10. Niveau 3 : 5 sur 5 en rouge, 3 sur 5 en noir. **18 victoires sur 20**, aucun dépassement, coup le plus long 4591 ms. Les 2 défaites se jouent en fin de partie, au-delà de notre horizon (défaite forcée vue 4 coups avant la fin, à la profondeur 7 à 9) |
| M4 | Ladder https://log200.thevhome.com/ (parties à 1000 ms) | .jar du 25 novembre : 33e sur 38, Elo provisoire 1594 après 8 parties. Les meilleures équipes sont à 2500-2600 ; niveaux 2 et 3 du serveur vers 1620-1660 |
| M5 | Version de ce soir (`a39155f`) contre la version du ladder, arbitre 100 parties à 400 ms | **80 victoires sur 100** (37 en rouge, 43 en noir), profondeur moyenne 4,6 contre 4,2, aucun dépassement |

Ce qu'on a appris sur le ladder : les parties s'y jouent à 1000 ms. Un tournoi à 5000 ms y a lieu chaque nuit à 08:00 UTC (3 h à Montréal) : double élimination, matchs au meilleur de 3, têtes de série selon l'Elo. Les deux premiers (eq200, eq417) jouent en multithread. Aucune de nos 8 parties n'a fini par un dépassement de temps.

## 3. Améliorations : état

| # | Tâche | Idée | État |
|---|---|---|---|
| A1 | T-01 | Garder le meilleur coup de l'itération interrompue | **Gardé** : 63 victoires sur 100 (commit `a39155f`) |
| A2 | T-01 | Seuil du tri à 2 | Écarté : 50 sur 100, et même temps qu'avec les coups killer |
| A3 | T-06 | Accélérer la recherche | **Fait** : profil, puis table des rayons et mobilité sans tableau (1,6 fois plus rapide, mêmes coups) |
| A4 | T-01 | Ordonnancement près des feuilles | **Fait** avec les coups killer : profondeur 5 atteinte 2,5 fois plus vite, mêmes coups. L'historique trié réduit encore les positions, mais coûte plus qu'il ne rapporte |
| A5 | T-05 | Réduction des coups tardifs (LMR) | Écarté : 5 victoires sur 24, série arrêtée. Une élimination pure des coups tardifs serait encore plus risquée |
| A6 | T-02 | Évaluation par territoire | À faire mardi, à valider par l'arbitre puis par le ladder |

Pistes pour mardi, par gain attendu :

1. Téléverser `a39155f` sur le ladder ce soir, avant le tournoi de nuit, pour mesurer le gain contre les autres équipes.
2. A6 et autres évaluations : le ladder sert de juge (Elo par build, contre une trentaine d'adversaires).
3. Analyser nos parties perdues du ladder : à quel moment l'évaluation se trompe.

## 4. Calendrier

| Quand | Quoi |
|---|---|
| Lundi 30, soir | M1 à M4 ; commit des correctifs de la revue |
| Mardi 1er, journée | A1 à A4, une série d'arbitre par changement (plusieurs en parallèle) ; A5 et A6 si le temps le permet |
| Mardi 1er, soir | Version finale (T-10) : série contre les niveaux 2 et 3 à 5 s dans les deux couleurs (T-08, T-09), téléversée sur le ladder ; pull request, tag `tournoi`, release |
| Mercredi 2 | `.jar` vérifié sur une machine du labo (Java 17), puis tournoi |

## 5. Répartition proposée

| Membre | Tâches |
|---|---|
| @DHMPROG | Mesures M3 et M4, A1, version finale et release |
| @SillyBiIIy | A2, A4, A5 (suite de T-01 et T-05) |
| @PeetaBread | A3 (T-06), relecture de la pull request |

## 6. Décisions prises le 30 novembre

1. Données publiques du ladder : lues (classement, nos parties, tournois de nuit).
2. M3 lancée sur l'ordinateur principal, dans une fenêtre visible, avec un tableau de bord des séries.
3. Les améliorations A1 à A6 sont toutes à essayer, chacune validée avant d'être gardée.
4. Les correctifs de la revue sont commités et poussés sur `point-de-controle-2-et-tournoi`.

## 8. Analyse de nos parties sur le ladder (1er décembre)

Version `eb3aeeb` (build `d2d6bf83`), parties à 1000 ms par coup, ouvertures de 2 demi-coups tirées au hasard par le ladder. 23e sur 40, Elo 1965 (pic 2064), 250 victoires sur 618.

**Selon l'adversaire** : 93 % de victoires contre les équipes sous 1700, 76 % entre 1700 et 2000, 25 % entre 2000 et 2300, 6 % au-dessus de 2300. Aucune différence entre rouge (130 sur 307) et noir (120 sur 308). Contre les niveaux du serveur : niveau 2, 18 sur 20 ; niveau 3, 28 sur 32 ; niveau 4, 4 sur 16 ; niveau 5, 0 sur 6. Contre les dix premières équipes : 8 victoires sur 167.

**Fiabilité** : 0 coup refusé par nos règles en rejouant 210 parties du ladder ; aucun dépassement de temps (coup le plus long 888 ms pour 1000, médiane 851 ms ; les adversaires prennent environ 900 ms).

**Quand on perd** (210 parties rejouées avec notre moteur, mobilité de notre pion moins celle de l'adversaire, en moyenne) :

| Demi-coups | Parties perdues | Parties gagnées |
|---|---|---|
| 0 à 11 | +0,4 à +1,0 | +0,6 |
| 12 à 23 | +0,8 à +1,3 | +0,3 à +0,4 |
| 24 à 35 | -0,1 à -0,2 | +1,2 à +1,6 |
| 36 à 47 | -0,9 à -2,0 | +2,8 à +3,5 |
| 48 et plus | -2,8 | +3,7 |

Dans les parties perdues, **nous menons à la mobilité pendant les 24 premiers demi-coups**, puis la tendance s'inverse. Les meilleures équipes acceptent d'avoir moins de déplacements tout de suite pour une meilleure position plus tard (espace, centre, zones qui leur restent). Notre évaluation, qui ne compte que les déplacements immédiats, ne voit pas ce prix.

**Pas un problème de profondeur en fin de partie** : d'après le temps des coups (un client qui a trouvé une issue forcée joue vite), dans nos défaites, chaque camp voit l'issue forcée environ 7 demi-coups avant la fin, en même temps. La partie est déjà perdue avant que l'un ou l'autre ne le prouve.

**Conséquence** : le gain restant est dans l'évaluation du milieu de partie (espace, territoire), pas dans la vitesse. Nos essais d'évaluation du 21 novembre étaient jugés contre notre propre IA, qui a la même faiblesse : le ladder, qui oppose des IA différentes, est le bon juge pour ce type de changement.

## 7. Reste à faire (30 novembre, 21 h)

Version du tournoi : **`eb3aeeb`** (un fil), `Client-eq307.jar` à la racine. Le multithread est écarté (55 sur 100, puis 37 sur 96) et gardé sur la branche `t06-multithread`.

1. Fait : `eb3aeeb` (build `d2d6bf83` du ladder) est 23e sur 39, Elo 1968 après 614 parties (250 victoires), contre 1686 (31e) pour la version du 25 novembre. Devant les niveaux 2 (1752) et 3 (1648) du serveur ; le premier est à 2580. Prochain tournoi du ladder : 2 décembre, 12:00 UTC (7 h à Montréal).
2. Les 2 défaites contre le niveau 3 (en noir) se jouent en fin de partie : la défaite forcée n'est vue que 4 coups avant la fin. Piste pour mardi : chercher plus loin quand peu de cases restent libres (le facteur de branchement y est plus petit), ou une évaluation de fin de partie quand les pions sont séparés.
3. Pull request de `point-de-controle-2-et-tournoi` vers `main`, relue par un membre ; tag `tournoi` et release avec le `.jar` (CONTRIBUTING, section 7).
4. Mercredi : `.jar` vérifié sur une machine du labo (Java 17).

## 9. Nuit du 1er au 2 décembre et choix du .jar remis

Remise : **mercredi 2 décembre, 13 h 30**.

- Territoire (T-02, branche `t02-territoire`) : moins bon dans les quatre réglages essayés (6 sur 29, 10 sur 31, 14 sur 40, 10 sur 40 contre `eb3aeeb` à 1000 ms). Abandonné.
- Cette nuit sur le ladder : la version multithread simple (branche `t06-multithread`, commit `c8e36fd`, build `f2ccafb2`), seule variante non négative contre nous-mêmes (55 sur 100). Le ladder la juge contre une trentaine d'IA et vérifie sa tenue du temps sur une autre machine.
- **Demain matin, règle de décision** : si `f2ccafb2` dépasse nettement l'Elo d'`eb3aeeb` (1965 sur 618 parties), sans aucun dépassement de temps, elle devient la version remise ; sinon on remet `eb3aeeb` (`Client-eq307.jar` de la racine, validé contre le serveur et sous Java 17).
- Ensuite : fusion de la PR #44 (une approbation requise), tag `tournoi`, release avec le `.jar` choisi.

### Résultat (2 décembre, 10 h 30)

| | `eb3aeeb` (build `d2d6bf83`) | multithread (build `f2ccafb2`) |
|---|---|---|
| Parties sur le ladder (1000 ms) | 655, 264 victoires | 595, 240 victoires |
| Elo à la fin | 1965 (23e) | 2060 (21e) |
| Performance contre les mêmes notes d'adversaires | 1974 (plus ou moins 14) | 2030 (plus ou moins 15) |
| Adversaires sous 1700 / 1700 à 2000 / 2000 à 2300 / au-dessus | 93 % / 73 % / 24 % / 4 % | 97 % / 81 % / 34 % / 6 % |
| Rouge / noir | 136 sur 327 / 128 sur 328 | 130 sur 297 / 110 sur 298 |
| Dépassements de temps de notre part | 0 | 0 (les 7 de la nuit sont ceux d'eq116) |
| Coup le plus long | 888 ms | 888 ms |

- L'écart de 95 points d'Elo est surtout un effet de la nuit : les niveaux 2, 3 et 4 du serveur, qui ne changent pas, y ont pris 17 à 35 points. Corrigé de cette dérive, le gain est de 20 à 40 points, à peine plus que l'incertitude (environ 20 points).
- Le ladder a joué `f2ccafb2` avec `multithread: false` : la recherche n'y a sans doute eu qu'un coeur, donc un seul fil (`availableProcessors() - 1`, au moins 1). Le gain des fils sur les i7 vPro du labo n'est mesuré nulle part, sinon par les 55 victoires sur 100 de l'arbitre.
- Tournoi du ladder de ce matin (5 s par coup, 32 équipes, `f2ccafb2`) : 13e. Victoires contre eq100 (2-1) et eq400 (2-0), défaites contre eq200 (2-0) et eq407 (2-0). Coup le plus long 4520 ms pour 5000.

**Décision : pas de gain net, on remet `eb3aeeb`** (`Client-eq307.jar` de la racine, empreinte `d2d6bf83`), la seule version validée contre le serveur à 5 s dans les deux couleurs et sous Java 17. La version multithread reste sur la branche `t06-multithread`.

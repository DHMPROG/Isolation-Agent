# Reste à faire pour le CP2

Remise : **mercredi 25 novembre 2026**, à la séance. Le programme sera testé en rouge et en noir contre le niveau 1, doit respecter le temps alloué et jouer plusieurs parties de suite sans être redémarré.

## Déjà fait

Sur la branche `point-de-controle-2-et-tournoi`. La pull request n'est pas encore ouverte.

- **CP2-01, CP2-02** : temps par coup tiré du message 0 (réserve de 10 %, au moins 150 ms) et approfondissement itératif. La profondeur atteinte s'affiche à chaque coup.
- **CP2-03** : le coup adverse est vérifié ; un coup invalide est signalé sans planter. Tests dans le groupe CP2-03.
- **CP2-04** (Eliott) : sur un message 4, le client annule son coup et en envoie aussitôt un autre, jamais un coup déjà refusé ; le message 5 affiche le résultat. Vérifié de bout en bout avec un faux serveur (nouveau coup 13 ms après le 4).
- **CP2-05** : un message illisible n'arrête plus le client pour les parties suivantes.
- **CP2-06** : 31 victoires sur 32 contre le niveau 1, en rouge et en noir, à 1 s et à 5 s par coup. Aucun dépassement de temps, aucun coup refusé, coup le plus long 4,5 s sur 5.
- En plus : table de transposition (T-04) et arbitre local `java Build.java arena` pour comparer deux versions (T-07).
- **CP2-08** (25 novembre) : avec le `.jar` regénéré, CP2-03 rétabli et T-01 compris, 5 victoires sur 5 en rouge et 5 sur 5 en noir contre le niveau 1 à 5 s, sans redémarrer le client. Coup le plus long 4 509 ms.

## À faire

| ID | Tâche | Responsable |
|---|---|---|
| CP2-07 | Le .jar sur une machine du laboratoire | À prendre |
| CP2-09 | Démonstration et release cp2 | À prendre |
| Revue | Relire et approuver la pull request de la branche | Un membre |

### CP2-07 : le .jar sur une machine du laboratoire (à prendre)

- **Quoi** : `java Build.java jar`, puis `java -jar Client-eq307.jar` contre le serveur sur une machine du labo (Java 17). Noter la procédure exacte dans le README.
- **Pourquoi** : un nom ou une exécution non conforme peut coûter tous les points.

### CP2-09 : démonstration et release cp2 (à prendre)

- **Quoi** : répétition complète de la démo. Tag `cp2`, jar généré depuis ce tag et publié dans une release GitHub (CONTRIBUTING, section 7). Ajouter au README une section « Démonstration du point de contrôle 2 », comme pour le CP1.

### Revue de la branche (un membre)

- **Quoi** : relire et approuver la pull request de `point-de-controle-2-et-tournoi` quand elle sera ouverte. Il faut au moins une approbation avant la fusion.

## Calendrier proposé

| Quand | Quoi |
|---|---|
| Mardi 24, soir | Pull request relue et fusionnée dans `main`, série finale (CP2-08), tag `cp2` et release (CP2-09) |
| Mercredi 25 | Test du .jar sur une machine du labo (CP2-07), puis démonstration |

## Message à envoyer

```
Salut l'équipe, voici ce qu'il reste pour le CP2 (remise mercredi 25 novembre).

Déjà fait (branche point-de-controle-2-et-tournoi, PR pas encore ouverte) :
- CP2-01/02 : temps par coup et approfondissement itératif, profondeur affichée à chaque coup
- CP2-03 : coup adverse vérifié et signalé s'il est invalide, avec tests
- CP2-04 (merci Eliott) : messages 4 et 5 gérés, vérifiés avec un faux serveur
- CP2-05 : un message illisible n'arrête plus le client
- CP2-06 : 31 victoires sur 32 contre le niveau 1, en rouge et en noir, à 1 s et 5 s, aucun dépassement de temps ni coup refusé
- En plus : table de transposition (T-04) et arbitre local java Build.java arena (T-07)

À faire :
1. CP2-07 (à prendre) : java Build.java jar puis java -jar Client-eq307.jar sur une machine du labo (Java 17), et noter la procédure dans le README.
2. CP2-08 (à prendre) : refaire une série batch contre le niveau 1 avec la version finale (5 parties par couleur, 5 s), résultat dans le journal de la ROADMAP.
3. CP2-09 (à prendre) : répétition de la démo, tag cp2, jar généré depuis ce tag et publié dans une release GitHub (CONTRIBUTING, section 7).
4. Relire et approuver la PR de ma branche quand je l'ouvre (au moins une approbation avant la fusion).

Calendrier proposé :
- mardi soir : PR fusionnée dans main, série finale, tag cp2 et release
- mercredi : test sur une machine du labo, puis démo
```

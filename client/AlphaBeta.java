import java.util.List;

/**
 * Choix du coup à jouer : algorithme Minimax avec élagage alpha-bêta.
 *
 * <p>Dépendances : {@link MoveGenerator} pour les coups possibles, {@link Evaluator} pour évaluer les feuilles de
 * l'arbre. La recherche travaille sur un seul {@link Board}, modifié avec {@link Board#play} et {@link Board#undo}.
 */
final class AlphaBeta {

    /**
     * Nombre de positions explorées sous la racine par la dernière recherche. Il montre ce que l'élagage économise :
     * comparer sa valeur après {@link #bestMove} et après {@link #bestMoveMinimax} sur la même position.
     */
    static long nodes;

    /**
     * Cherche le meilleur coup d'un joueur avec l'élagage alpha-bêta. Le coup choisi est le même qu'avec
     * {@link #bestMoveMinimax} à profondeur égale, mais beaucoup moins de positions sont explorées.
     *
     * @param b      position actuelle ; elle doit être identique au retour de la méthode
     * @param player joueur qui doit jouer
     * @param depth  profondeur de recherche, en demi-coups, au moins 1
     * @return le meilleur coup trouvé, ou {@code null} si player n'a aucun coup valide
     * @throws IllegalArgumentException si depth est inférieure à 1
     */
    static Move bestMove(Board b, int player, int depth) {
        // TODO CP2-01 : respecter le temps alloué par coup (ajouter une échéance en paramètre)
        return search(b, player, depth, true);
    }

    /**
     * Même recherche sans élagage (Minimax, CP1-09). Elle sert de référence pour vérifier {@link #bestMove}.
     *
     * @param b      position actuelle ; elle doit être identique au retour de la méthode
     * @param player joueur qui doit jouer
     * @param depth  profondeur de recherche, en demi-coups, au moins 1
     * @return le meilleur coup trouvé, ou {@code null} si player n'a aucun coup valide
     * @throws IllegalArgumentException si depth est inférieure à 1
     */
    static Move bestMoveMinimax(Board b, int player, int depth) {
        return search(b, player, depth, false);
    }

    /**
     * Racine de la recherche, commune à Minimax et à alpha-bêta : essaie chaque coup et garde le premier qui obtient
     * le meilleur score.
     *
     * @param b      position actuelle ; elle doit être identique au retour de la méthode
     * @param player joueur qui doit jouer
     * @param depth  profondeur de recherche, en demi-coups, au moins 1
     * @param prune  true pour l'élagage alpha-bêta, false pour Minimax
     * @return le meilleur coup trouvé, ou {@code null} si player n'a aucun coup valide
     * @throws IllegalArgumentException si depth est inférieure à 1
     */
    private static Move search(Board b, int player, int depth, boolean prune) {
        if (depth < 1)
            throw new IllegalArgumentException("La profondeur doit être au moins 1 : " + depth);

        nodes = 0;
        Move best = null;
        int bestScore = Integer.MIN_VALUE;
        for (Move m : MoveGenerator.moves(b, player)) {
            b.play(m);
            int score;
            try {
                // alpha = meilleur score trouvé : un coup qui ne peut pas faire mieux est abandonné au plus tôt
                score = prune ? alphaBeta(b, false, player, depth - 1, bestScore, Integer.MAX_VALUE)
                        : minMax(b, false, player, depth - 1);
            } finally {
                b.undo(m);
            }
            if (best == null || score > bestScore) {
                best = m;
                bestScore = score;
            }
        }
        return best;
    }

    /**
     * Minimax récursif à profondeur fixe.
     *
     * @param b      plateau actuel
     * @param isMax  true si c'est à player de jouer (noeud MAX), false si c'est à son adversaire (noeud MIN)
     * @param player joueur MAX, celui qui cherche son coup ; il ne change pas pendant la recherche
     * @param depth  profondeur restante, en demi-coups
     * @return la valeur de la position du point de vue de player
     */
    private static int minMax(Board b, boolean isMax, int player, int depth) {
        nodes++;
        int toMove = isMax ? player : 1 - player;
        // Feuille : les déplacements suffisent pour savoir si le joueur au trait est bloqué, sans créer tous les coups
        if (depth == 0 && MoveGenerator.destinations(b, toMove).length > 0)
            return Evaluator.evaluate(b, player);
        List<Move> moves = MoveGenerator.moves(b, toMove);
        if (moves.isEmpty()) // le joueur au trait ne peut pas jouer et perd ; + depth : préférer la victoire la plus rapide
            return isMax ? -Evaluator.WIN - depth : Evaluator.WIN + depth;

        int best = isMax ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (Move m : moves) {
            b.play(m);
            int score;
            try {
                score = minMax(b, !isMax, player, depth - 1);
            } finally {
                b.undo(m);
            }
            best = isMax ? Math.max(best, score) : Math.min(best, score);
        }
        return best;
    }

    /**
     * Minimax avec élagage alpha-bêta : les coups qui ne peuvent plus changer le résultat ne sont pas explorés.
     *
     * @param b      plateau actuel
     * @param isMax  true si c'est à player de jouer (noeud MAX), false si c'est à son adversaire (noeud MIN)
     * @param player joueur MAX, celui qui cherche son coup ; il ne change pas pendant la recherche
     * @param depth  profondeur restante, en demi-coups
     * @param alpha  meilleur score déjà garanti à MAX ailleurs dans l'arbre
     * @param beta   meilleur score déjà garanti à MIN ailleurs dans l'arbre
     * @return la valeur de {@link #minMax} si elle est strictement entre alpha et beta ; sinon une valeur au plus
     *         égale à alpha ou au moins égale à beta, du même côté que la valeur de minMax
     */
    private static int alphaBeta(Board b, boolean isMax, int player, int depth, int alpha, int beta) {
        nodes++;
        int toMove = isMax ? player : 1 - player;
        // Mêmes feuilles et mêmes fins de partie que minMax, pour choisir les mêmes coups
        if (depth == 0 && MoveGenerator.destinations(b, toMove).length > 0)
            return Evaluator.evaluate(b, player);
        List<Move> moves = MoveGenerator.moves(b, toMove);
        if (moves.isEmpty())
            return isMax ? -Evaluator.WIN - depth : Evaluator.WIN + depth;

        int best = isMax ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        for (Move m : moves) {
            b.play(m);
            int score;
            try {
                score = alphaBeta(b, !isMax, player, depth - 1, alpha, beta);
            } finally {
                b.undo(m);
            }
            if (isMax) {
                best = Math.max(best, score);
                alpha = Math.max(alpha, best);
            } else {
                best = Math.min(best, score);
                beta = Math.min(beta, best);
            }
            if (beta <= alpha)
                break; // élagage : l'autre joueur a déjà mieux ailleurs et ne laissera pas la partie arriver ici
        }
        return best;
    }
}

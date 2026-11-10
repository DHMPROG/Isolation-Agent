import java.util.List;

/**
 * Choix du coup à jouer : algorithme Minimax avec élagage alpha-bêta.
 *
 * <p>Dépendances : {@link MoveGenerator} pour les coups possibles, {@link Evaluator} pour évaluer les feuilles de
 * l'arbre. La recherche travaille sur un seul {@link Board}, modifié avec {@link Board#play} et {@link Board#undo}.
 */
final class AlphaBeta {

    /**
     * Cherche le meilleur coup d'un joueur.
     *
     * @param b      position actuelle ; elle doit être identique au retour de la méthode
     * @param player joueur qui doit jouer
     * @param depth  profondeur de recherche, en demi-coups, au moins 1
     * @return le meilleur coup trouvé, ou {@code null} si player n'a aucun coup valide
     * @throws IllegalArgumentException si depth est inférieure à 1
     */
    static Move bestMove(Board b, int player, int depth) {
        // TODO CP1-10 : élagage alpha-bêta
        // TODO CP2-01 : respecter le temps alloué par coup (ajouter une échéance en paramètre)
        if (depth < 1)
            throw new IllegalArgumentException("La profondeur doit être au moins 1 : " + depth);
        
        Move best = null;
        int bestScore = Integer.MIN_VALUE;
        for (Move m : MoveGenerator.moves(b, player)) {
            b.play(m);
            int score;
            try {
                score = minMax(b, false, player, depth - 1);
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
        List<Move> moves = MoveGenerator.moves(b, isMax ? player : 1 - player);
        if (moves.isEmpty()) // le joueur au trait ne peut pas jouer et perd ; + depth : préférer la victoire la plus rapide
            return isMax ? -Evaluator.WIN - depth : Evaluator.WIN + depth;
        if (depth == 0)
            return Evaluator.evaluate(b, player);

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
     * l'algorithme Alpha-Beta.
     *
     * @param b Plateau actuel
     * @param player Joueur MAX (RED ou BLACK)
     * @param depth Profondeur maximale
     * @return Meilleur coup, ou null si aucun coup possible
     */
    static Move bestMoveAlphaBeta(Board b, int player, int depth) {
        if (depth < 1)
            throw new IllegalArgumentException("La profondeur doit être au moins 1 : " + depth);

        List<Move> availableMoves = MoveGenerator.moves(b, player);
        Move bestMove = null;
        int bestScore = Integer.MIN_VALUE;
        int alpha = Integer.MIN_VALUE;
        int beta = Integer.MAX_VALUE;

        for (Move m : availableMoves) {
            b.play(m);
            int score;
            try {
                score = alphaBeta(b, false, player, depth - 1, alpha, beta);
            } finally {
                b.undo(m);
            }
            if (bestMove == null || score > bestScore) {
                bestMove = m;
                bestScore = score;
            }
            alpha = Math.max(alpha, bestScore);
        }
        return bestMove;
    }


    /**
     *  Alpha-Beta récursif.
     *
     * @param b Plateau actuel
     * @param isMax True si c'est le tour de MAX
     * @param player Joueur MAX (ne change jamais)
     * @param depth Profondeur restante
     * @param alpha Meilleur score garanti pour MAX
     * @param beta Meilleur score garanti pour MIN
     * @return Score de la position
     */
    private static int alphaBeta(Board b, boolean isMax, int player, int depth, int alpha, int beta) {
        
        int currentPlayer = isMax ? player : 1 - player;

        List<Move> availableMoves = MoveGenerator.moves(b, isMax ? player : 1 - player);
        if (availableMoves.isEmpty())
            return isMax ? -Evaluator.WIN - depth : Evaluator.WIN + depth;
        if (depth == 0)
            return Evaluator.evaluate(b, player);

        if (isMax) {
            int bestScore = Integer.MIN_VALUE;

            for (Move m : availableMoves) {
                b.play(m);
                int score;

                try {
                    score = alphaBeta(b, false, player, depth - 1, alpha, beta);
                } finally {
                    b.undo(m);
                }

                bestScore = Math.max(bestScore, score);
                alpha = Math.max(alpha, bestScore);
                if (beta <= alpha) {
                    break; // élagage
                }
            }

            return bestScore;
        } else {
            int bestScore = Integer.MAX_VALUE;

            for (Move m : availableMoves) {
                b.play(m);
                int score;

                try {
                    score = alphaBeta(b, true, player, depth - 1, alpha, beta);
                } finally {
                    b.undo(m);
                }

                bestScore = Math.min(bestScore, score);
                beta = Math.min(beta, bestScore);
                if (beta <= alpha) {
                    break; // élagage
                }
            }

            return bestScore;
        }
    }

}

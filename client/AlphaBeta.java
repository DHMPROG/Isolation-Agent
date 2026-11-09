/**
 * Choix du coup à jouer : algorithme Minimax avec élagage alpha-bêta.
 *
 * <p>Dépendances : {@link MoveGenerator} pour les coups possibles, {@link Evaluator} pour évaluer les feuilles de
 * l'arbre. La recherche travaille sur un seul {@link Board}, modifié avec {@link Board#play} et {@link Board#undo}.
 */
import java.util.List;

final class AlphaBeta {

    private static final int WIN_SCORE=Evaluator.WIN;

    /**
     * Cherche le meilleur coup d'un joueur.
     *
     * @param b      position actuelle ; elle doit être identique au retour de la méthode
     * @param player joueur qui doit jouer
     * @param depth  profondeur de recherche, en demi-coups
     * @return le meilleur coup trouvé, ou {@code null} si player n'a aucun coup valide
     * @throws UnsupportedOperationException tant que les tâches CP1-09 et CP1-10 ne sont pas faites
     */
    static Move bestMove(Board b, int player, int depth) {
        // TODO CP1-09, CP1-10 : Minimax à profondeur fixe, puis élagage alpha-bêta
        // TODO CP2-01 : respecter le temps alloué par coup (ajouter une échéance en paramètre)

        if(depth < 1) {
            throw new IllegalArgumentException("La profondeur doit etre >= 1");
        }

        List<Move> availableMoves = MoveGenerator.moves(b, player);
        Move bestMove=null;
        int bestScore=Integer.MIN_VALUE;

        for(Move move : availableMoves){
            //simulate move
            b.play(move);

            int score; 
            try{ 
                score = minMax(b,false,player,depth-1);
            } finally {
                b.undo(move);
            }

            if(bestMove == null || score > bestScore){
                bestMove=move;
                bestScore=score;
            }

        }

        return bestMove;

        // throw new UnsupportedOperationException("À implémenter (CP1-09, CP1-10)");
    }

     /**
     * Algorithme Minimax récursif.
     *
     * @param b Plateau actuel
     * @param isMax True si c'est le tour de MAX
     * @param player Joueur MAX (ne change jamais)
     * @param depth Profondeur restante
     */
    private static int minMax(Board b, boolean isMax, int player, int depth){
        // whos turn is it?
        int currentPlayer = isMax ? player : 1-player;

        List<Move> availableMoves = MoveGenerator.moves(b, currentPlayer);

        //no moves possible = current player loses
        if(availableMoves.isEmpty()){
            return isMax ? -WIN_SCORE-depth : WIN_SCORE+depth;
        }

        if(isMax){
            int bestScore = Integer.MIN_VALUE;

            for(Move move : availableMoves){
                b.play(move);
                int score;

                try {
                    score=minMax(b, false, currentPlayer, depth-1);
                } finally {
                    b.undo(move);
                }

                bestScore= Math.max(bestScore, score);
            }

            return bestScore;

        } else {

            int bestScore = Integer.MAX_VALUE;

            for(Move move : availableMoves){
                b.play(move);
                int score;

                try{
                    score=minMax(b, true, currentPlayer, -1);
                } finally {
                    b.undo(move);
                }
                bestScore=Math.min(bestScore, score);
            }

            return bestScore;
        }
    }
}

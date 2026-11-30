/**
 * Fonctions d'évaluation (heuristiques) : estiment à quel point une position est favorable à un joueur, sans
 * explorer les coups suivants. {@link AlphaBeta} les utilise aux feuilles de l'arbre de recherche.
 *
 * <p>Labo Isolation - GR03 - Équipe 307
 *
 * @author Amine Dahmane
 * @author Eliott Demers-Gagné
 * @author Mattias Gasparello
 */
final class Evaluator {
    /**
     * Valeur d'une position gagnée (-WIN pour une position perdue), plus grande que
     * toute valeur de mobilité.
     */
    static final int WIN = 1_000_000;

    /**
     * Évalue une position du point de vue d'un joueur : différence de mobilité (nombre de déplacements possibles).
     *
     * <p>Les variantes essayées pour T-02 et T-03 (mobilité pondérée, cases voisines libres, centralité, espace
     * local, espace de chaque pion quand ils sont séparés) ont toutes fait moins bien en mode batch : voir le tableau
     * « Comparer deux versions de l'IA » du README.
     *
     * <p>Un pion sans déplacement n'a perdu que si l'autre pion ne fait pas partie de ce qui le bloque : sinon,
     * l'autre pion doit bouger au coup suivant et lui libère une case. La position reçoit alors la différence de
     * mobilité, et non une valeur de victoire.
     *
     * @param b      plateau à évaluer
     * @param player joueur du point de vue duquel la position est évaluée
     * @return une valeur positive si la position est favorable à player, négative sinon ; les positions gagnantes
     *         et perdantes doivent recevoir les valeurs extrêmes
     */
    static int evaluate(Board b, int player) {
        return evaluate(b, player, MoveGenerator.mobility(b, player), MoveGenerator.mobility(b, 1 - player));
    }

    /**
     * Même évaluation, avec les deux mobilités déjà calculées : aux feuilles, la recherche les connaît déjà (T-06).
     *
     * @param b                plateau à évaluer
     * @param player           joueur du point de vue duquel la position est évaluée
     * @param playerMobility   {@code MoveGenerator.mobility(b, player)}
     * @param opponentMobility {@code MoveGenerator.mobility(b, 1 - player)}
     * @return la même valeur que {@link #evaluate(Board, int)}
     */
    static int evaluate(Board b, int player, int playerMobility, int opponentMobility) {
        if (playerMobility > 0 && opponentMobility > 0) // cas courant : inutile de savoir si les pions se touchent
            return playerMobility - opponentMobility;
        int opponent = 1 - player;
        boolean touching = Math.abs(b.pawn[player] % b.cols - b.pawn[opponent] % b.cols) <= 1
                && Math.abs(b.pawn[player] / b.cols - b.pawn[opponent] / b.cols) <= 1;
        if (playerMobility == 0 && opponentMobility == 0) {
            return 0;
        } else if (playerMobility == 0 && !touching) {
            return -WIN;
        } else if (opponentMobility == 0 && !touching) {
            return WIN;
        }
        return playerMobility - opponentMobility;
    }
}

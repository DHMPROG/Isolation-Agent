/**
 * Fonctions d'évaluation (heuristiques) : estiment à quel point une position est favorable à un joueur, sans
 * explorer les coups suivants. {@link AlphaBeta} les utilise aux feuilles de l'arbre de recherche.
 */
final class Evaluator {
    /**
     * Valeur d'une position gagnée (-WIN pour une position perdue), plus grande que
     * toute valeur de mobilité.
     */
    static final int WIN = 1_000_000;

    /**
     * Évalue une position du point de vue d'un joueur.
     *
     * @param b      plateau à évaluer
     * @param player joueur du point de vue duquel la position est évaluée
     * @return une valeur positive si la position est favorable à player, négative sinon ; les positions gagnantes
     *         et perdantes doivent recevoir les valeurs extrêmes
     */
    static int evaluate(Board b, int player) {

        int opponent = 1 - player;
        int playerMobility = MoveGenerator.destinations(b, player).length;
        int opponentMobility = MoveGenerator.destinations(b, opponent).length;
        if (playerMobility == 0 && opponentMobility == 0) {
            return 0;
        } else if (playerMobility == 0) {
            return -WIN;
        } else if (opponentMobility == 0) {
            return WIN;
        }
        return playerMobility - opponentMobility;
    }
}

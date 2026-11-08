/**
 * Fonctions d'évaluation (heuristiques) : estiment à quel point une position est favorable à un joueur, sans
 * explorer les coups suivants. {@link AlphaBeta} les utilise aux feuilles de l'arbre de recherche.
 */
final class Evaluator {

    /**
     * Évalue une position du point de vue d'un joueur.
     *
     * @param b      plateau à évaluer
     * @param player joueur du point de vue duquel la position est évaluée
     * @return une valeur positive si la position est favorable à player, négative sinon ; les positions gagnantes
     *         et perdantes doivent recevoir les valeurs extrêmes
     * @throws UnsupportedOperationException tant que la tâche CP1-08 n'est pas faite
     */
    static int evaluate(Board b, int player) {
        // TODO CP1-08 : fonction d'évaluation statique de base, par exemple la mobilité du joueur moins celle de
        //  l'adversaire (MoveGenerator.destinations)
        throw new UnsupportedOperationException("À implémenter (CP1-08)");
    }
}

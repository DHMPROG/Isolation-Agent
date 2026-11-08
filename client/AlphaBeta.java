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
     * @param depth  profondeur de recherche, en demi-coups
     * @return le meilleur coup trouvé, ou {@code null} si player n'a aucun coup valide
     * @throws UnsupportedOperationException tant que les tâches CP1-09 et CP1-10 ne sont pas faites
     */
    static Move bestMove(Board b, int player, int depth) {
        // TODO CP1-09, CP1-10 : Minimax à profondeur fixe, puis élagage alpha-bêta
        // TODO CP2-01 : respecter le temps alloué par coup (ajouter une échéance en paramètre)
        throw new UnsupportedOperationException("À implémenter (CP1-09, CP1-10)");
    }
}

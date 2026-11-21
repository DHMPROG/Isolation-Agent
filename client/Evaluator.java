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
     * Poids d'une case d'espace d'avance quand les deux pions sont séparés (T-03) : plus que toute différence de
     * mobilité (au plus 24), car l'espace décide alors de qui sera bloqué le premier.
     */
    static final int SPACE = 100;

    /**
     * Évalue une position du point de vue d'un joueur : différence de mobilité (nombre de déplacements possibles),
     * ou différence d'espace si les deux pions sont séparés.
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
        int mine = space(b, player);
        if (mine >= 0) // pions séparés : chacun ne joue plus que dans sa zone, le plus à l'étroit est bloqué le premier
            return SPACE * (mine - space(b, opponent)) + playerMobility - opponentMobility;
        return playerMobility - opponentMobility;
    }

    /** Marques du parcours de {@link #space} : une case est vue si sa marque vaut {@link #stamp}. */
    private static int[] seen = new int[0], stack = new int[0];
    private static int stamp;

    /**
     * Espace d'un joueur séparé de son adversaire (T-03) : nombre de cases libres reliées à son pion de proche en
     * proche, par des cases voisines dans les 8 directions. Comme le pion se déplace en ligne droite sans traverser
     * de case occupée, ce sont exactement les cases qu'il peut encore atteindre en un ou plusieurs coups.
     *
     * <p>Parcours en profondeur qui essaie d'abord la case voisine en direction du pion adverse : quand les pions ne
     * sont pas séparés, le cas le plus fréquent, il le rejoint en quelques cases au lieu de parcourir tout le plateau.
     *
     * @param b      plateau
     * @param player joueur
     * @return le nombre de cases de sa zone, sans compter celle du pion, ou -1 si la zone touche le pion adverse
     *         (les deux pions partagent alors le même espace)
     */
    static int space(Board b, int player) {
        if (seen.length != b.cells.length) {
            seen = new int[b.cells.length];
            stack = new int[b.cells.length];
        }
        if (++stamp == 0) { // après 4 milliards de parcours, les anciennes marques reviendraient
            java.util.Arrays.fill(seen, 0);
            stamp = 1;
        }
        int cols = b.cols, other = b.pawn[1 - player], tx = other % cols, ty = other / cols;
        int top = 0, count = 0;
        stack[top++] = b.pawn[player];
        seen[b.pawn[player]] = stamp;
        while (top > 0) {
            int sq = stack[--top], x = sq % cols, y = sq / cols;
            int px = Integer.signum(tx - x), py = Integer.signum(ty - y), toward = -1;
            count++;
            for (int dy = -1; dy <= 1; dy++)
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx, ny = y + dy, next = ny * cols + nx;
                    if ((dx | dy) == 0 || nx < 0 || ny < 0 || nx >= cols || ny >= b.rows)
                        continue;
                    if (next == other)
                        return -1;
                    if (seen[next] != stamp && b.cells[next] == Board.EMPTY) {
                        seen[next] = stamp;
                        if (dx == px && dy == py)
                            toward = next;
                        else
                            stack[top++] = next;
                    }
                }
            if (toward >= 0)
                stack[top++] = toward; // empilée en dernier, donc explorée en premier
        }
        return count - 1;
    }
}

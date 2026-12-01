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

    /** Distances (en coups) de chaque case aux deux pions, et file du parcours en largeur : réutilisées d'un appel à l'autre. */
    private static int[] near = new int[0], far = new int[0], queue = new int[0];

    /**
     * Territoire (T-02) : nombre de cases que le pion de player atteint en moins de coups que le pion adverse, moins
     * le nombre de cases que l'adversaire atteint le premier. Les distances sont comptées en vrais coups du jeu (de 1
     * à 3 cases en ligne droite, sans traverser une case occupée). Quand les pions sont séparés, c'est la différence
     * de taille de leurs zones.
     *
     * <p>Les parties du ladder montrent pourquoi : dans nos défaites, nous menons à la mobilité jusqu'au 24e
     * demi-coup, puis l'adversaire, qui s'est gardé plus d'espace, prend le dessus.
     *
     * <p>shortcut: tableaux partagés, donc un seul fil de recherche à la fois ; à revoir si la recherche passe sur
     * plusieurs fils.
     *
     * @param b      plateau
     * @param player joueur du point de vue duquel le territoire est compté
     * @return positif si player a plus d'espace que son adversaire
     */
    static int territory(Board b, int player) {
        int n = b.cells.length;
        if (near.length != n) {
            near = new int[n];
            far = new int[n];
            queue = new int[n];
        }
        distances(b, b.pawn[player], near);
        distances(b, b.pawn[1 - player], far);
        int score = 0;
        for (int i = 0; i < n; i++)
            score += Integer.compare(far[i], near[i]); // +1 si player arrive le premier, -1 si c'est l'adversaire
        return score;
    }

    /**
     * Parcours en largeur depuis une case : nombre minimal de coups pour atteindre chaque case libre.
     *
     * @param b     plateau
     * @param start case de départ (celle d'un pion)
     * @param dist  rempli : distance en coups, {@code Integer.MAX_VALUE} si la case est inaccessible
     */
    private static void distances(Board b, int start, int[] dist) {
        java.util.Arrays.fill(dist, Integer.MAX_VALUE);
        dist[start] = 0;
        int head = 0, tail = 0;
        queue[tail++] = start;
        while (head < tail) {
            int sq = queue[head++], ray = 24 * sq;
            for (int dir = 0; dir < 8; dir++)
                for (int k = 0; k < 3; k++) {
                    int to = b.rays[ray + 3 * dir + k];
                    if (to < 0 || b.cells[to] != Board.EMPTY)
                        break;
                    if (dist[to] == Integer.MAX_VALUE) {
                        dist[to] = dist[sq] + 1;
                        queue[tail++] = to;
                    }
                }
        }
    }
}

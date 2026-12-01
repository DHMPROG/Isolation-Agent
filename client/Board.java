/**
 * Plateau de jeu et état de la partie : contenu des cases, position des deux pions et nombre de cases détruites.
 *
 * <p>Les cases sont rangées dans un tableau à une dimension, dans l'ordre où le serveur les transmet (rangée du haut
 * en premier). Une case est donc désignée par un seul entier, son indice dans {@link #cells}. Ce choix évite de
 * créer des objets pendant la recherche, où le plateau est consulté à chaque noeud.
 *
 * <p>La recherche ne copie jamais le plateau : elle applique un coup avec {@link #play(Move)}, explore la suite,
 * puis revient en arrière avec {@link #undo(Move)}.
 *
 * <p>Dépendances : {@link GameConnection} pour l'indice de chaque joueur ({@code RED} = 0, {@code BLACK} = 1) et
 * {@link Move} pour les coups.
 *
 * <p>Labo Isolation - GR03 - Équipe 307
 *
 * @author Amine Dahmane
 * @author Eliott Demers-Gagné
 * @author Mattias Gasparello
 */
final class Board {

    /** Valeurs des cases, identiques à celles du serveur : 0 libre, 1 détruite, 3 pion noir, 5 pion rouge. */
    static final int EMPTY = 0, DESTROYED = 1, BLACK_PAWN = 3, RED_PAWN = 5;

    /** Nombre de colonnes (A, B, ...) et de rangées du plateau, reçus dans le message 0. */
    final int cols, rows;

    /**
     * Contenu des cases. La case de la colonne x (0 = A) et de la ligne y (0 = rangée du haut) est à l'indice
     * {@code y * cols + x} ; sa rangée dans la notation est {@code rows - y}. {@link Move#square} et
     * {@link Move#name} font la conversion avec la notation "G1".
     */
    final int[] cells;

    /** Indice de la case de chaque pion : {@code pawn[GameConnection.RED]} et {@code pawn[GameConnection.BLACK]}. */
    final int[] pawn = new int[2];

    /** Nombre de cases détruites, y compris celles du plateau initial. Il détermine la phase de jeu. */
    int destroyed;

    /**
     * Clé de hachage de Zobrist du contenu des cases (T-04) : le ou exclusif des nombres de {@link #keys} de chaque
     * case non libre. {@link #play} et {@link #undo} la mettent à jour en quelques opérations, sans parcourir le
     * plateau. Deux positions différentes ont presque toujours des clés différentes.
     */
    long hash;

    /**
     * Table des rayons (T-06) : la case à {@code dist} cases (1 à 3) de la case {@code sq} dans la direction
     * {@code dir} (0 à 7, celles de {@link MoveGenerator#step}) est à l'indice {@code 24 * sq + 3 * dir + dist - 1} ;
     * -1 si elle sort du plateau. Calculée une fois par plateau : la recherche n'a plus de division à faire pour
     * trouver une case voisine, ce qui la rend environ 1,6 fois plus rapide.
     */
    final int[] rays;

    /** Un nombre au hasard par case et par contenu : indice {@code 3 * case + valeur / 2} (détruite, noir, rouge). */
    private final long[] keys;

    /**
     * Construit le plateau à partir des valeurs reçues avec le message 1 ou 2.
     *
     * @param cols nombre de colonnes, reçu dans le message 0
     * @param rows nombre de rangées, reçu dans le message 0
     * @param data les {@code cols * rows} valeurs des cases séparées par des espaces, rangée du haut en premier
     * @throws IllegalArgumentException si le nombre de valeurs est incorrect, si une valeur n'est pas un entier ou
     *                                  est inconnue, ou si un des deux pions est absent
     */
    Board(int cols, int rows, String data) {
        this.cols = cols;
        this.rows = rows;
        String[] values = data.trim().split("\\s+");
        if (values.length != cols * rows)
            throw new IllegalArgumentException("Plateau invalide : " + values.length + " cases reçues.");

        cells = new int[cols * rows];
        pawn[GameConnection.RED] = pawn[GameConnection.BLACK] = -1;
        for (int i = 0; i < cells.length; i++) {
            cells[i] = Integer.parseInt(values[i]);
            switch (cells[i]) {
                case EMPTY -> { }
                case DESTROYED -> destroyed++;
                case RED_PAWN -> pawn[GameConnection.RED] = i;
                case BLACK_PAWN -> pawn[GameConnection.BLACK] = i;
                default -> throw new IllegalArgumentException("Valeur de case inconnue : " + cells[i]);
            }
        }
        if (pawn[GameConnection.RED] < 0 || pawn[GameConnection.BLACK] < 0)
            throw new IllegalArgumentException("Pion manquant sur le plateau reçu.");

        rays = new int[24 * cells.length];
        for (int sq = 0; sq < cells.length; sq++)
            for (int dir = 0; dir < 8; dir++)
                for (int dist = 1; dist <= 3; dist++)
                    rays[24 * sq + 3 * dir + dist - 1] = MoveGenerator.step(this, sq, dir, dist);

        keys = new java.util.Random(cells.length).longs(3L * cells.length).toArray(); // mêmes clés à chaque partie
        for (int i = 0; i < cells.length; i++)
            if (cells[i] != EMPTY)
                hash ^= keys[3 * i + cells[i] / 2];
    }

    /**
     * Copie indépendante d'un plateau : chaque fil de la recherche (T-06) joue et annule ses coups sur sa propre copie.
     * La table des rayons et les nombres de Zobrist ne changent jamais : ils sont partagés.
     *
     * @param other plateau à copier
     */
    Board(Board other) {
        cols = other.cols;
        rows = other.rows;
        cells = other.cells.clone();
        pawn[GameConnection.RED] = other.pawn[GameConnection.RED];
        pawn[GameConnection.BLACK] = other.pawn[GameConnection.BLACK];
        destroyed = other.destroyed;
        hash = other.hash;
        rays = other.rays;
        keys = other.keys;
    }

    /**
     * Applique un coup : déplace le pion qui se trouve sur la case de départ, puis détruit une case.
     * Le coup n'est pas vérifié, pour rester rapide pendant la recherche.
     *
     * @param m coup valide, produit par {@link MoveGenerator#moves} ou vérifié au préalable
     */
    void play(Move m) {
        movePawn(m.from(), m.to());
        cells[m.destroy()] = DESTROYED;
        hash ^= keys[3 * m.destroy()];
        destroyed++;
    }

    /**
     * Annule un coup et remet le plateau exactement dans son état précédent.
     *
     * @param m le dernier coup appliqué avec {@link #play(Move)} et pas encore annulé
     */
    void undo(Move m) {
        cells[m.destroy()] = EMPTY;
        hash ^= keys[3 * m.destroy()];
        destroyed--;
        movePawn(m.to(), m.from());
    }

    /**
     * Déplace le pion présent sur une case vers une autre et met à jour sa position dans {@link #pawn}.
     *
     * @param from case occupée par un pion
     * @param to   case libre où poser le pion
     */
    private void movePawn(int from, int to) {
        int piece = cells[from];
        cells[from] = EMPTY;
        cells[to] = piece;
        hash ^= keys[3 * from + piece / 2] ^ keys[3 * to + piece / 2];
        pawn[piece == RED_PAWN ? GameConnection.RED : GameConnection.BLACK] = to;
    }

    /**
     * Plateau en texte, pour le débogage à la console : les lettres des colonnes, puis une ligne par rangée en
     * commençant par celle du haut, comme dans la fenêtre du serveur. R : pion rouge, N : pion noir, # : case
     * détruite, . : case libre.
     *
     * @return par exemple {@code "12 . . . . . N . . . . . ."} pour la rangée 12 avec le pion noir en F12
     */
    @Override
    public String toString() {
        StringBuilder out = new StringBuilder("  ");
        for (int x = 0; x < cols; x++)
            out.append(' ').append((char) ('A' + x));
        for (int i = 0; i < cells.length; i++) {
            if (i % cols == 0)
                out.append(String.format("%n%2d", rows - i / cols));
            out.append(' ').append(switch (cells[i]) {
                case RED_PAWN -> 'R';
                case BLACK_PAWN -> 'N';
                case DESTROYED -> '#';
                default -> '.';
            });
        }
        return out.toString();
    }
}

/** Plateau et état de la partie. */
final class Board {

    // Valeurs des cases transmises par le serveur
    static final int EMPTY = 0, DESTROYED = 1, BLACK_PAWN = 3, RED_PAWN = 5;

    final int cols, rows;
    /** Case (x, y) à l'indice y * cols + x, où y = 0 est la rangée du haut (rangée = rows - y). */
    final int[] cells;
    /** Case du pion de chaque joueur, indexée par GameConnection.RED et GameConnection.BLACK. */
    final int[] pawn = new int[2];
    int destroyed;

    /** data : les valeurs des cases reçues avec les messages 1 et 2. */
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
    }

    /** Applique m, qui doit être valide (généré par MoveGenerator ou vérifié) : déplace le pion, puis détruit une case. */
    void play(Move m) {
        movePawn(m.from(), m.to());
        cells[m.destroy()] = DESTROYED;
        destroyed++;
    }

    /** Annule m, qui doit être le dernier coup appliqué. */
    void undo(Move m) {
        cells[m.destroy()] = EMPTY;
        destroyed--;
        movePawn(m.to(), m.from());
    }

    private void movePawn(int from, int to) {
        int piece = cells[from];
        cells[from] = EMPTY;
        cells[to] = piece;
        pawn[piece == RED_PAWN ? GameConnection.RED : GameConnection.BLACK] = to;
    }
}

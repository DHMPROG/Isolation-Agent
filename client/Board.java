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
        throw new UnsupportedOperationException("À implémenter (CP1-01)");
    }

    void play(Move m) {
        throw new UnsupportedOperationException("À implémenter (CP1-03)");
    }

    void undo(Move m) {
        throw new UnsupportedOperationException("À implémenter (CP1-03)");
    }
}

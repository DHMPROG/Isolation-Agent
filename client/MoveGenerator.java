import java.util.Arrays;
import java.util.List;

/** Génération des coups valides. */
final class MoveGenerator {

    // Les 8 directions : (DX[i], DY[i]), y croissant vers le bas du plateau
    private static final int[] DX = {-1, 0, 1, -1, 1, -1, 0, 1};
    private static final int[] DY = {-1, -1, -1, 0, 0, 1, 1, 1};

    /** Case située à dist cases de square dans la direction dir, ou -1 si elle est hors du plateau. */
    static int step(Board b, int square, int dir, int dist) {
        int x = square % b.cols + DX[dir] * dist, y = square / b.cols + DY[dir] * dist;
        return x < 0 || y < 0 || x >= b.cols || y >= b.rows ? -1 : y * b.cols + x;
    }

    /** Cases d'arrivée du pion de player : 1 à 3 cases en ligne droite, sans traverser de case occupée. */
    static int[] destinations(Board b, int player) {
        int[] out = new int[24];
        int n = 0;
        for (int dir = 0; dir < 8; dir++) {
            for (int dist = 1; dist <= 3; dist++) {
                int sq = step(b, b.pawn[player], dir, dist);
                if (sq < 0 || b.cells[sq] != Board.EMPTY)
                    break; // bord, case détruite ou pion adverse
                out[n++] = sq;
            }
        }
        return Arrays.copyOf(out, n);
    }

    static int[] targets(Board b, int opponent) {
        throw new UnsupportedOperationException("À implémenter (CP1-05)");
    }

    static List<Move> moves(Board b, int player) {
        throw new UnsupportedOperationException("À implémenter (CP1-06)");
    }
}

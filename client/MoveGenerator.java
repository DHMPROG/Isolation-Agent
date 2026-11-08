import java.util.ArrayList;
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

    /**
     * Cases destructibles autour du pion de opponent, selon le nombre de cases déjà détruites :
     * moins de 10 : distance 3, sinon 2, sinon 1 ; de 10 à 19 : distance 2, sinon 1 ; 20 et plus : 1 ou 2.
     */
    static int[] targets(Board b, int opponent) {
        if (b.destroyed >= 20)
            return freeSquares(b, b.pawn[opponent], 1, 2);
        int[] out = {};
        for (int dist = b.destroyed < 10 ? 3 : 2; dist >= 1 && out.length == 0; dist--)
            out = freeSquares(b, b.pawn[opponent], dist, dist);
        return out;
    }

    /** Cases libres situées de min à max cases de square en ligne droite, dans les 8 directions. */
    private static int[] freeSquares(Board b, int square, int min, int max) {
        int[] out = new int[16];
        int n = 0;
        for (int dir = 0; dir < 8; dir++) {
            for (int dist = min; dist <= max; dist++) {
                int sq = step(b, square, dir, dist);
                if (sq >= 0 && b.cells[sq] == Board.EMPTY)
                    out[n++] = sq;
            }
        }
        return Arrays.copyOf(out, n);
    }

    /**
     * Tous les coups de player. Comme le serveur (vérifié en S-05), les cibles se calculent pion soulevé :
     * la case de départ est destructible, la case d'arrivée compte pour le choix de la distance mais ne peut
     * pas être détruite. Un déplacement dont la seule cible serait sa case d'arrivée est donc interdit.
     */
    static List<Move> moves(Board b, int player) {
        List<Move> moves = new ArrayList<>();
        int from = b.pawn[player], piece = b.cells[from];
        b.cells[from] = Board.EMPTY;
        int[] targets = targets(b, 1 - player);
        b.cells[from] = piece;
        for (int to : destinations(b, player))
            for (int target : targets)
                if (target != to)
                    moves.add(new Move(from, to, target));
        return moves;
    }
}

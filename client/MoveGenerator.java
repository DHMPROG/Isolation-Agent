import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Génération des coups valides, selon les règles du jeu telles qu'elles ont été vérifiées contre le serveur
 * (tâche S-05, section « Règles vérifiées contre le serveur » du README).
 *
 * <p>Un coup se fait en deux étapes : déplacer son pion de 1 à 3 cases en ligne droite ({@link #destinations}),
 * puis détruire une case à une distance donnée du pion adverse ({@link #targets}). {@link #moves} combine les deux.
 *
 * <p>Les cases sont des indices dans {@link Board#cells}. Les méthodes retournent des tableaux d'entiers plutôt que
 * des listes d'objets, car elles sont appelées à chaque noeud de la recherche.
 *
 * <p>Labo Isolation - GR03 - Équipe 307
 *
 * @author Amine Dahmane
 * @author Eliott Demers-Gagné
 * @author Mattias Gasparello
 */
final class MoveGenerator {

    /** Décalage en colonne de chacune des 8 directions (vers la droite si positif). */
    private static final int[] DX = {-1, 0, 1, -1, 1, -1, 0, 1};
    /** Décalage en ligne de chacune des 8 directions (vers le bas si positif, comme les lignes de {@link Board#cells}). */
    private static final int[] DY = {-1, -1, -1, 0, 0, 1, 1, 1};

    /**
     * Case située à une distance donnée d'une autre, dans une direction donnée.
     *
     * @param b      plateau, pour ses dimensions
     * @param square case de départ
     * @param dir    direction, de 0 à 7 (indice dans {@code DX} et {@code DY})
     * @param dist   nombre de cases à parcourir
     * @return l'indice de la case atteinte, ou -1 si elle est hors du plateau
     */
    static int step(Board b, int square, int dir, int dist) {
        // Calcul en (x, y) : avec un indice seul, sortir à droite d'une rangée ferait revenir à gauche de la suivante
        int x = square % b.cols + DX[dir] * dist, y = square / b.cols + DY[dir] * dist;
        return x < 0 || y < 0 || x >= b.cols || y >= b.rows ? -1 : y * b.cols + x;
    }

    /**
     * Cases d'arrivée possibles du pion d'un joueur : de 1 à 3 cases en ligne droite dans les 8 directions.
     * Le pion ne peut ni traverser ni atteindre une case occupée (case détruite ou pion adverse).
     *
     * @param b      plateau
     * @param player joueur ({@code GameConnection.RED} ou {@code GameConnection.BLACK})
     * @return les indices des cases d'arrivée, sans doublon ; un tableau vide signifie que le pion est bloqué et
     *         que le joueur a perdu
     */
    static int[] destinations(Board b, int player) {
        int[] out = new int[24]; // au plus 8 directions x 3 cases
        int n = 0, ray = 24 * b.pawn[player];
        for (int dir = 0; dir < 8; dir++) {
            for (int dist = 1; dist <= 3; dist++) {
                int sq = b.rays[ray + 3 * dir + dist - 1];
                if (sq < 0 || b.cells[sq] != Board.EMPTY)
                    break; // bord, case détruite ou pion adverse : le reste de la direction est inaccessible
                out[n++] = sq;
            }
        }
        return Arrays.copyOf(out, n);
    }

    /**
     * Mobilité d'un joueur : le nombre de ses cases d'arrivée, comme {@code destinations(b, player).length}, mais sans
     * créer de tableau. Appelée à chaque feuille de la recherche (T-06).
     *
     * @param b      plateau
     * @param player joueur
     * @return le nombre de cases d'arrivée possibles ; 0 si le pion est bloqué
     */
    static int mobility(Board b, int player) {
        int n = 0, ray = 24 * b.pawn[player];
        for (int dir = 0; dir < 8; dir++)
            for (int dist = 1; dist <= 3; dist++) {
                int sq = b.rays[ray + 3 * dir + dist - 1];
                if (sq < 0 || b.cells[sq] != Board.EMPTY)
                    break;
                n++;
            }
        return n;
    }

    /**
     * Cases que l'on peut détruire autour du pion adverse, selon la phase de jeu :
     * <ul>
     *   <li>moins de 10 cases détruites : distance 3, sinon 2, sinon 1 ;</li>
     *   <li>de 10 à 19 : distance 2, sinon 1 ;</li>
     *   <li>20 et plus : distance 1 ou 2, au choix.</li>
     * </ul>
     * La distance se compte en ligne droite dans les 8 directions, sans ligne de vue : une case occupée entre le
     * pion et la cible ne protège pas celle-ci. « Sinon » signifie qu'on ne passe à la distance inférieure que s'il
     * n'y a aucune case libre à la distance demandée.
     *
     * @param b        plateau, avec le nombre de cases détruites avant le coup en cours
     * @param opponent joueur dont le pion sert de centre
     * @return les indices des cases destructibles, sans doublon
     */
    static int[] targets(Board b, int opponent) {
        if (b.destroyed >= 20)
            return freeSquares(b, b.pawn[opponent], 1, 2);
        int[] out = {};
        // Repli sur la distance inférieure tant qu'aucune case libre n'est trouvée
        for (int dist = b.destroyed < 10 ? 3 : 2; dist >= 1 && out.length == 0; dist--)
            out = freeSquares(b, b.pawn[opponent], dist, dist);
        return out;
    }

    /**
     * Cases libres situées entre min et max cases d'une case donnée, en ligne droite dans les 8 directions.
     *
     * @param b      plateau
     * @param square case centrale
     * @param min    distance minimale, au moins 1
     * @param max    distance maximale, au plus min + 1 (taille du tableau de résultat)
     * @return les indices des cases libres trouvées
     */
    private static int[] freeSquares(Board b, int square, int min, int max) {
        int[] out = new int[16]; // au plus 8 directions x 2 distances
        int n = 0;
        for (int dir = 0; dir < 8; dir++) {
            for (int dist = min; dist <= max; dist++) {
                int sq = b.rays[24 * square + 3 * dir + dist - 1];
                if (sq >= 0 && b.cells[sq] == Board.EMPTY)
                    out[n++] = sq;
            }
        }
        return Arrays.copyOf(out, n);
    }

    /**
     * Tous les coups valides d'un joueur : chaque déplacement possible, combiné avec chaque case destructible.
     *
     * <p>Règle du serveur, vérifiée en S-05 : les cases destructibles se calculent « pion soulevé », c'est-à-dire
     * sans le pion qui joue. La case de départ peut donc être détruite. La case d'arrivée compte comme libre pour
     * choisir la distance, mais elle ne peut pas être détruite : un déplacement dont la seule cible serait sa propre
     * case d'arrivée est impossible.
     *
     * @param b      plateau ; il est modifié temporairement, puis remis dans son état initial
     * @param player joueur qui doit jouer
     * @return les coups valides, sans doublon ; une liste vide signifie que le joueur ne peut pas jouer et a perdu
     */
    static List<Move> moves(Board b, int player) {
        List<Move> moves = new ArrayList<>();
        int from = b.pawn[player], piece = b.cells[from];
        // Pion soulevé : les cibles ne dépendent pas de la case d'arrivée, on les calcule une seule fois
        b.cells[from] = Board.EMPTY;
        int[] targets = targets(b, 1 - player);
        b.cells[from] = piece;
        for (int to : destinations(b, player))
            for (int target : targets)
                if (target != to) // le pion va occuper la case d'arrivée
                    moves.add(new Move(from, to, target));
        return moves;
    }
}

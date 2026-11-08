import java.util.*;

/** Tests du moteur de jeu, sans dépendance externe. Exécution : voir la section Tests du README. */
class Tests {

    static int failures;

    public static void main(String[] args) {
        boardReading();

        System.out.println(failures == 0 ? "Tous les tests passent." : failures + " test(s) en échec.");
        if (failures > 0) System.exit(1);
    }

    static void check(boolean ok, String what) {
        if (!ok) {
            failures++;
            System.out.println("ÉCHEC : " + what);
        }
    }

    /** Plateau initial de l'énoncé : pion noir en F12 (indice 5), pion rouge en G1 (indice 138). */
    static void boardReading() {
        int[] values = new int[144];
        values[5] = Board.BLACK_PAWN;
        values[138] = Board.RED_PAWN;
        values[0] = values[143] = Board.DESTROYED;
        Board b = new Board(12, 12, Arrays.toString(values).replaceAll("[\\[\\],]", ""));

        check(b.pawn[GameConnection.RED] == 138, "lecture : position du pion rouge");
        check(b.pawn[GameConnection.BLACK] == 5, "lecture : position du pion noir");
        check(b.destroyed == 2, "lecture : nombre de cases détruites");
        check(b.cells[0] == Board.DESTROYED && b.cells[1] == Board.EMPTY, "lecture : contenu des cases");

        for (String bad : new String[] {"0 0 3", "7 " + "0 ".repeat(142) + "3"}) {
            try {
                new Board(12, 12, bad);
                check(false, "lecture : plateau invalide accepté : " + bad.substring(0, 5));
            } catch (IllegalArgumentException expected) { }
        }
    }
}

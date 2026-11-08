import java.util.*;

/** Tests du moteur de jeu, sans dépendance externe. Exécution : voir la section Tests du README. */
class Tests {

    static int failures;

    /** Plateau 12 x 12 servant seulement aux conversions entre notation et indices. */
    static final Board B12 = new Board(12, 12, "5 3" + " 0".repeat(142));

    public static void main(String[] args) {
        boardReading();
        moveNotation();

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

    static void moveNotation() {
        Move m = new Move(138, 112, 2); // G1, E3, C12
        check(m.equals(Move.parse("G1-E3-C12", B12)), "notation : format G1-E3-C12");
        check(m.equals(Move.parse("G1E3C12", B12)), "notation : format G1E3C12");
        check(m.equals(Move.parse(" g1-e3-c12\n", B12)), "notation : minuscules et espaces");
        check(m.notation(B12).equals("G1-E3-C12"), "notation : écriture");
        check(Move.parse("A8-A8", B12) == null, "notation : coup factice A8-A8");
        check(Move.name(0, B12).equals("A12") && Move.name(143, B12).equals("L1"), "notation : coins");

        for (int sq = 0; sq < 144; sq++)
            check(Move.square(Move.name(sq, B12), B12) == sq, "notation : aller-retour de la case " + sq);

        for (String bad : new String[] {"M1-A1-A2", "A13-A1-A2", "A0-A1-A2", "A1-A2-A3-A4", "A1", "bonjour", ""}) {
            try {
                Move.parse(bad, B12);
                check(false, "notation : coup invalide accepté : " + bad);
            } catch (IllegalArgumentException expected) { }
        }
    }
}

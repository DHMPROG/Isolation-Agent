import java.util.*;

/**
 * Tests du moteur de jeu (Board, Move, MoveGenerator), sans bibliothèque externe ni serveur.
 * Exécution : voir la section Tests du README.
 *
 * <p>Les positions sont décrites en notation ("G1") sur un plateau 12 x 12. Chaque test affiche un message
 * commençant par « ÉCHEC » quand une vérification échoue.
 */
class Tests {

    /** Nombre de vérifications en échec depuis le début de l'exécution. */
    static int failures;

    /** Plateau 12 x 12 servant seulement aux conversions entre notation et indices. */
    static final Board B12 = new Board(12, 12, "5 3" + " 0".repeat(142));

    /**
     * Exécute tous les tests.
     *
     * @param args inutilisé
     */
    public static void main(String[] args) {
        boardReading();
        moveNotation();
        playUndo();
        destinations();
        targets();
        moves();
        randomGames();

        System.out.println(failures == 0 ? "Tous les tests passent." : failures + " test(s) en échec.");
        if (failures > 0) System.exit(1); // code de sortie 1 : utilisable dans un script
    }

    /**
     * Enregistre une vérification.
     *
     * @param ok   résultat de la vérification
     * @param what description affichée si la vérification échoue
     */
    static void check(boolean ok, String what) {
        if (!ok) {
            failures++;
            System.out.println("ÉCHEC : " + what);
        }
    }

    /**
     * Indice d'une case sur le plateau 12 x 12.
     *
     * @param name nom de la case, par exemple "G1"
     * @return l'indice de la case
     */
    static int sq(String name) {
        return Move.square(name, B12);
    }

    /**
     * Vérifie qu'un tableau de cases contient exactement les cases attendues, sans doublon.
     *
     * @param squares  indices des cases obtenues
     * @param expected noms des cases attendues, séparés par des espaces (l'ordre n'a pas d'importance)
     * @param what     description du test
     */
    static void checkSquares(int[] squares, String expected, String what) {
        Set<String> got = new TreeSet<>();
        for (int s : squares)
            got.add(Move.name(s, B12));
        Set<String> want = new TreeSet<>(expected.isEmpty() ? List.of() : List.of(expected.split(" ")));
        check(got.equals(want) && got.size() == squares.length, what + " : attendu " + want + ", obtenu " + got);
    }

    /**
     * Notation des coups, pour comparer des ensembles de coups.
     *
     * @param moves coups sur le plateau 12 x 12
     * @return les coups en notation "G1-E3-C12", triés
     */
    static Set<String> notations(List<Move> moves) {
        Set<String> out = new TreeSet<>();
        for (Move m : moves)
            out.add(m.notation(B12));
        return out;
    }

    /**
     * Construit un plateau 12 x 12 comme s'il était reçu du serveur.
     *
     * @param red       case du pion rouge
     * @param black     case du pion noir
     * @param destroyed cases détruites
     * @return le plateau
     */
    static Board board(String red, String black, String... destroyed) {
        int[] values = new int[144];
        values[sq(red)] = Board.RED_PAWN;
        values[sq(black)] = Board.BLACK_PAWN;
        for (String d : destroyed)
            values[sq(d)] = Board.DESTROYED;
        return new Board(12, 12, Arrays.toString(values).replaceAll("[\\[\\],]", ""));
    }

    /**
     * Cases à détruire pour fixer la phase de jeu sans toucher au centre du plateau.
     *
     * @param n     nombre de cases prises dans les rangées 12 puis 11 (au plus 24)
     * @param extra cases à ajouter à la liste
     * @return les cases extra suivies des n cases de remplissage
     */
    static String[] filler(int n, String... extra) {
        List<String> out = new ArrayList<>(List.of(extra));
        for (int i = 0; i < n; i++)
            out.add(Move.name(i, B12));
        return out.toArray(new String[0]);
    }

    /** Lecture du plateau (CP1-01) : positions de départ de l'énoncé, G1 (indice 138) et F12 (indice 5). */
    static void boardReading() {
        Board b = board("G1", "F12", "A12", "L1");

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

    /** Lecture et écriture des coups (CP1-02) : formats acceptés, coup factice, aller-retour, coups invalides. */
    static void moveNotation() {
        Move m = new Move(138, 112, 2); // G1, E3, C12
        check(m.equals(Move.parse("G1-E3-C12", B12)), "notation : format G1-E3-C12");
        check(m.equals(Move.parse("G1E3C12", B12)), "notation : format G1E3C12");
        check(m.equals(Move.parse(" g1-e3-c12\n", B12)), "notation : minuscules et espaces");
        check(m.equals(Move.parse("G1 - E3 - C12", B12)), "notation : format du serveur G1 - E3 - C12");
        check(m.notation(B12).equals("G1-E3-C12"), "notation : écriture");
        check(Move.parse("A8-A8", B12) == null, "notation : coup factice A8-A8");
        check(Move.name(0, B12).equals("A12") && Move.name(143, B12).equals("L1"), "notation : coins");

        for (int sq = 0; sq < 144; sq++)
            check(Move.square(Move.name(sq, B12), B12) == sq, "notation : aller-retour de la case " + sq);

        for (String bad : new String[] {"M1-A1-A2", "A13-A1-A2", "A0-A1-A2", "A1-A2-A3-A4", "G1-E3", "A1", "bonjour", ""}) {
            try {
                Move.parse(bad, B12);
                check(false, "notation : coup invalide accepté : " + bad);
            } catch (IllegalArgumentException expected) { }
        }
    }

    /** Application et annulation des coups (CP1-03). */
    static void playUndo() {
        Board b = board("G1", "F12");
        int[] initial = b.cells.clone();
        Move red = Move.parse("G1-G4-F9", b), black = Move.parse("F12-C9-G1", b);

        b.play(red);
        check(b.cells[sq("G1")] == Board.EMPTY && b.cells[sq("G4")] == Board.RED_PAWN
                && b.pawn[GameConnection.RED] == sq("G4"), "play : déplacement du pion rouge");
        check(b.cells[sq("F9")] == Board.DESTROYED && b.destroyed == 1, "play : case détruite");

        b.play(black); // détruit la case que le pion rouge vient de quitter
        check(b.pawn[GameConnection.BLACK] == sq("C9") && b.cells[sq("G1")] == Board.DESTROYED
                && b.destroyed == 2, "play : coup du noir");

        b.undo(black);
        b.undo(red);
        check(Arrays.equals(b.cells, initial) && b.destroyed == 0 && b.pawn[GameConnection.RED] == sq("G1")
                && b.pawn[GameConnection.BLACK] == sq("F12"), "undo : plateau initial retrouvé");
    }

    /** Déplacements (CP1-04) : figures 2 (a) et 2 (b) de l'énoncé transposées autour de F6, coins, bords. */
    static void destinations() {
        final int RED = GameConnection.RED;
        checkSquares(MoveGenerator.destinations(board("F6", "L12"), RED),
                "F7 F8 F9 F5 F4 F3 E6 D6 C6 G6 H6 I6 E7 D8 C9 G7 H8 I9 E5 D4 C3 G5 H4 I3",
                "déplacements : figure 2 (a)");
        checkSquares(MoveGenerator.destinations(board("F6", "L12", "E7", "G6", "H4", "C3"), RED),
                "F7 F8 F9 G7 H8 I9 E6 D6 C6 E5 D4 F5 F4 F3 G5",
                "déplacements : figure 2 (b), les cases détruites bloquent");
        checkSquares(MoveGenerator.destinations(board("A1", "L12"), RED),
                "A2 A3 A4 B1 C1 D1 B2 C3 D4", "déplacements : coin A1");
        checkSquares(MoveGenerator.destinations(board("L12", "A1"), RED),
                "L11 L10 L9 K12 J12 I12 K11 J10 I9", "déplacements : coin L12");
        checkSquares(MoveGenerator.destinations(board("A6", "L12"), RED),
                "A7 A8 A9 A5 A4 A3 B6 C6 D6 B7 C8 D9 B5 C4 D3", "déplacements : bord gauche");
        checkSquares(MoveGenerator.destinations(board("F6", "F8", "E7", "G6", "H4", "C3"), RED),
                "F7 G7 H8 I9 E6 D6 C6 E5 D4 F5 F4 F3 G5", "déplacements : le pion adverse bloque");
        checkSquares(MoveGenerator.destinations(board("A1", "L12", "A2", "B1", "C3"), RED),
                "B2", "déplacements : pion presque isolé");
        checkSquares(MoveGenerator.destinations(board("A1", "L12", "A2", "B1", "B2"), RED),
                "", "déplacements : pion isolé");
        checkSquares(MoveGenerator.destinations(board("A1", "B2", "A2", "B1"), RED),
                "", "déplacements : pion isolé par le pion adverse");
    }

    /** Cases à détruire (CP1-05) : figure 3 de l'énoncé autour du pion noir en F6, limites de phase, replis. */
    static void targets() {
        final int BLACK = GameConnection.BLACK;
        String dist1 = "E7 F7 G7 E6 G6 E5 F5 G5", dist2 = "D8 F8 H8 D6 H6 D4 F4 H4";
        String dist3 = "C9 F9 I9 C6 I6 C3 F3 I3";

        checkSquares(MoveGenerator.targets(board("L1", "F6"), BLACK), dist3, "destruction : figure 3 (a)");
        checkSquares(MoveGenerator.targets(board("L1", "F6", filler(9)), BLACK), dist3, "destruction : 9 cases, phase 1");
        checkSquares(MoveGenerator.targets(board("L1", "F6", filler(10)), BLACK), dist2, "destruction : figure 3 (b)");
        checkSquares(MoveGenerator.targets(board("L1", "F6", filler(19)), BLACK), dist2, "destruction : 19 cases, phase 2");
        checkSquares(MoveGenerator.targets(board("L1", "F6", filler(20)), BLACK), dist1 + " " + dist2,
                "destruction : figure 3 (c)");

        checkSquares(MoveGenerator.targets(board("F9", "F6", "C9", "I3"), BLACK), "F3 I9 C6 I6 C3",
                "destruction : cases occupées ou détruites exclues");
        checkSquares(MoveGenerator.targets(board("L1", "F6", dist3.split(" ")), BLACK), dist2,
                "destruction : phase 1, repli sur la distance 2");
        checkSquares(MoveGenerator.targets(board("L1", "A1"), BLACK), "A4 D4 D1", "destruction : pion adverse dans un coin");
        checkSquares(MoveGenerator.targets(board("L1", "A1", "A4", "D4", "D1", "A3", "C3", "C1"), BLACK), "A2 B2 B1",
                "destruction : phase 1, repli sur la distance 1");
        checkSquares(MoveGenerator.targets(board("L1", "A1", filler(10, "A3", "C3", "C1")), BLACK), "A2 B2 B1",
                "destruction : phase 2, repli sur la distance 1");
        checkSquares(MoveGenerator.targets(board("L1", "F6", "F7"), BLACK), dist3,
                "destruction : une case détruite entre les deux ne bloque pas la cible");
    }

    /** Coups complets (CP1-06), dont une position vérifiée contre le serveur. */
    static void moves() {
        final int RED = GameConnection.RED, BLACK = GameConnection.BLACK;

        // Position initiale : 15 déplacements, 5 cibles à distance 3 de F12 (C12 I12 F9 C9 I9)
        List<Move> initial = MoveGenerator.moves(board("G1", "F12"), RED);
        check(initial.size() == 75 && notations(initial).size() == 75, "coups : position initiale, 75 coups distincts");

        // La case quittée est destructible, la case d'arrivée ne l'est pas
        Set<String> m = notations(MoveGenerator.moves(board("F6", "F9"), RED));
        check(m.contains("F6-G6-F6") && m.contains("F6-I6-F6"), "coups : la case quittée est destructible");
        check(!m.contains("F6-I6-I6") && m.contains("F6-G6-I6"), "coups : la case d'arrivée n'est pas destructible");

        // Position vérifiée contre le serveur (19 cases détruites, phase 2) : B4 est la seule cible à distance 2
        // du pion rouge une fois le pion noir soulevé, donc tout déplacement vers B4 est refusé par le serveur.
        Board b = board("B2", "B3", "C12", "C4", "F6", "A1", "F12", "B1", "D9", "F1", "D3", "G1", "C3", "E1",
                "D4", "E2", "E3", "D2", "A4", "C2", "B5");
        check(notations(MoveGenerator.moves(b, BLACK)).equals(Set.of("B3-A2-B4", "B3-A3-B4")),
                "coups : déplacement vers la seule cible interdit (vérifié contre le serveur), obtenu "
                        + notations(MoveGenerator.moves(b, BLACK)));

        check(MoveGenerator.moves(board("A1", "L12", "A2", "B1", "B2"), RED).isEmpty(), "coups : pion isolé");
    }

    /**
     * Parties aléatoires complètes (CP1-07) : à chaque position, chaque coup généré respecte les règles ; à la fin,
     * undo ramène au plateau initial. La graine est fixe pour que les résultats soient reproductibles.
     */
    static void randomGames() {
        Random rnd = new Random(2026);
        int maxDestroyed = 0;
        for (int game = 0; game < 300; game++) {
            Board b = board("G1", "F12");
            int[] initial = b.cells.clone();
            Deque<Move> played = new ArrayDeque<>();
            for (int player = GameConnection.RED; ; player = 1 - player) {
                List<Move> moves = MoveGenerator.moves(b, player);
                if (moves.isEmpty())
                    break;
                Set<Integer> dests = new HashSet<>();
                for (int d : MoveGenerator.destinations(b, player))
                    dests.add(d);
                for (Move m : moves) {
                    boolean legal = m.from() == b.pawn[player] && dests.contains(m.to()) && m.destroy() != m.to()
                            && (b.cells[m.destroy()] == Board.EMPTY || m.destroy() == m.from());
                    if (!legal) {
                        check(false, "parties aléatoires : coup illégal " + m.notation(b));
                        return;
                    }
                }
                check(new HashSet<>(moves).size() == moves.size(), "parties aléatoires : coups en double");
                Move m = moves.get(rnd.nextInt(moves.size()));
                b.play(m);
                played.push(m);
            }
            maxDestroyed = Math.max(maxDestroyed, b.destroyed);
            while (!played.isEmpty())
                b.undo(played.pop());
            check(Arrays.equals(b.cells, initial) && b.destroyed == 0 && b.pawn[GameConnection.RED] == sq("G1")
                    && b.pawn[GameConnection.BLACK] == sq("F12"), "parties aléatoires : undo ramène au plateau initial");
        }
        check(maxDestroyed >= 20, "parties aléatoires : la phase 3 doit être atteinte");
    }
}

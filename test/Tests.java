import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Tests du moteur de jeu (Board, Move, MoveGenerator) et de l'IA (Evaluator, AlphaBeta), sans bibliothèque externe
 * ni serveur.
 * Exécution : {@code java Build.java test}, avec en option {@code --debug} pour le détail et {@code --plateaux}
 * pour écrire les positions testées dans des fichiers à ouvrir dans le serveur (voir la section Tests du README).
 *
 * <p>Les positions sont décrites en notation ("G1") sur un plateau 12 x 12. Une vérification en échec est toujours
 * affichée, avec ce qui était attendu et ce qui a été obtenu. En mode debug, les vérifications réussies sont aussi
 * affichées avec le résultat produit par le moteur, ainsi que le bilan et la durée de chaque groupe de tests.
 */
class Tests {

    /** Mode debug ({@code --debug}) : affiche aussi les vérifications réussies et le bilan de chaque groupe. */
    static boolean debug;

    /** Dossier où écrire les plateaux des tests ({@code --plateaux}), ou {@code null} pour ne rien écrire. */
    static Path boardsDir;

    /** Rangées du dernier plateau créé par {@link #board}, au format .brd, en attente d'écriture ; ou null. */
    static String pendingBoard;

    /** Joueur qui doit jouer sur ce plateau : 0 rouge (par défaut), 1 noir. */
    static int pendingTurn;

    /** Nombre de plateaux écrits dans le groupe en cours (pour numéroter les fichiers) et au total. */
    static int boardsInGroup, boardsWritten;

    /** Nombre total de vérifications faites et nombre de vérifications en échec. */
    static int checks, failures;

    /** Titre du groupe de tests en cours, rappelé devant chaque échec hors du mode debug. */
    static String group = "";

    /** Plateau 12 x 12 servant seulement aux conversions entre notation et indices. */
    static final Board B12 = new Board(12, 12, "5 3" + " 0".repeat(142));

    /**
     * Exécute tous les tests, groupe par groupe.
     *
     * @param args {@code --debug} pour afficher le détail de chaque vérification, {@code --plateaux} pour écrire les
     *             positions testées dans build/plateaux
     * @throws IOException si le dossier build/plateaux ne peut pas être créé
     */
    public static void main(String[] args) throws IOException {
        debug = List.of(args).contains("--debug");
        if (List.of(args).contains("--plateaux"))
            boardsDir = Files.createDirectories(Path.of("build", "plateaux"));
        long start = System.nanoTime();
        group("Lecture du plateau (CP1-01)", Tests::boardReading);
        group("Notation des coups (CP1-02)", Tests::moveNotation);
        group("play et undo (CP1-03)", Tests::playUndo);
        group("Déplacements (CP1-04)", Tests::destinations);
        group("Cases à détruire (CP1-05)", Tests::targets);
        group("Coups complets (CP1-06)", Tests::moves);
        group("Parties aléatoires (CP1-07)", Tests::randomGames);
        group("Évaluation (CP1-08)", Tests::evaluation);
        group("Minimax (CP1-09)", () -> search(AlphaBeta::bestMoveMinimax));
        group("Alpha-bêta (CP1-10)", () -> {
            search(AlphaBeta::bestMove);
            sameAsMinimax();
        });
        group("Affichage du plateau (CP1-12)", Tests::boardDisplay);
        group("Temps et approfondissement itératif (CP2-01, CP2-02)", Tests::timedSearch);
        group("Table de transposition (T-04)", Tests::transpositions);
        group("Coup adverse (CP2-03)", Tests::opponentMove);
        group("Coup refusé par le serveur (CP2-04)", Tests::refusedMove);
        group("Territoire (T-02)", Tests::territory);

        long ms = (System.nanoTime() - start) / 1_000_000;
        System.out.println(failures == 0
                ? "Tous les tests passent : " + checks + " vérifications en " + ms + " ms."
                : failures + " vérification(s) en échec sur " + checks + ".");
        if (boardsDir != null)
            System.out.println(boardsWritten + " plateaux écrits dans " + boardsDir.toAbsolutePath()
                    + ". Dans le serveur : flèche du bouton Start, puis « Démarrer depuis un plateau... ».");
        if (failures > 0) System.exit(1); // code de sortie 1 : utilisable dans un script
    }

    /**
     * Exécute un groupe de tests ; en mode debug, affiche son titre puis son bilan.
     *
     * @param title titre du groupe, avec la tâche de la feuille de route qu'il couvre
     * @param tests les tests du groupe
     */
    static void group(String title, Runnable tests) {
        group = title;
        boardsInGroup = 0;
        if (debug)
            System.out.println("== " + title);
        int checksBefore = checks, failuresBefore = failures;
        long start = System.nanoTime();
        tests.run();
        if (debug)
            System.out.printf("   -> %d vérification(s), %d en échec, %d ms%n%n", checks - checksBefore,
                    failures - failuresBefore, (System.nanoTime() - start) / 1_000_000);
    }

    /**
     * Enregistre une vérification. Elle est affichée si elle échoue, et toujours en mode debug. Avec
     * {@code --plateaux}, le plateau créé juste avant est écrit dans un fichier nommé d'après la vérification.
     *
     * @param ok     résultat de la vérification
     * @param what   description de la vérification
     * @param detail ce qui a été obtenu (et attendu, en cas d'échec) ; vide si la description suffit
     */
    static void check(boolean ok, String what, String detail) {
        checks++;
        if (!ok)
            failures++;
        String file = boardsDir != null && pendingBoard != null ? writeBoard(what) : null;
        if (!ok || debug)
            System.out.println((ok ? "   OK     " : "   ÉCHEC  ") + (debug ? "" : "[" + group + "] ") + what
                    + (detail.isEmpty() ? "" : " : " + detail) + (file == null ? "" : "   [" + file + "]"));
    }

    /**
     * Écrit le plateau en attente dans un fichier .brd que le serveur sait ouvrir. Format, vérifié contre le
     * serveur : une première ligne avec le joueur qui doit jouer (0 rouge, 1 noir), puis les rangées de 12 à 1 avec
     * les valeurs du protocole (0 libre, 1 détruite, 3 pion noir, 5 pion rouge).
     *
     * @param what description de la vérification, reprise dans le nom du fichier
     * @return le nom du fichier écrit, par exemple "CP1-04-02 figure 2 (b), les cases détruites bloquent.brd"
     */
    static String writeBoard(String what) {
        String task = group.replaceAll(".*\\((.*)\\).*", "$1"); // "Déplacements (CP1-04)" donne "CP1-04"
        String name = String.format("%s-%02d %s.brd", task, ++boardsInGroup, what.replaceAll("[\\\\/:*?\"<>|]", "-"));
        try {
            Files.writeString(boardsDir.resolve(name), pendingTurn + "\n" + pendingBoard);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        boardsWritten++;
        pendingBoard = null; // un seul fichier par plateau, même s'il sert à plusieurs vérifications
        return name;
    }

    /**
     * Enregistre une vérification sans détail.
     *
     * @param ok   résultat de la vérification
     * @param what description de la vérification
     */
    static void check(boolean ok, String what) {
        check(ok, what, "");
    }

    /**
     * Vérifie qu'une entrée invalide est refusée avec IllegalArgumentException.
     *
     * @param action action qui doit lever l'exception
     * @param what   description de l'entrée invalide
     */
    static void checkRejected(Runnable action, String what) {
        try {
            action.run();
            check(false, what, "acceptée alors qu'elle devrait être refusée");
        } catch (IllegalArgumentException expected) {
            check(true, what, "« " + expected.getMessage() + " »");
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
     * Nom d'une case sur le plateau 12 x 12.
     *
     * @param square indice de la case
     * @return le nom de la case, par exemple "G1"
     */
    static String name(int square) {
        return Move.name(square, B12);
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
            got.add(name(s));
        Set<String> want = new TreeSet<>(expected.isEmpty() ? List.of() : List.of(expected.split(" ")));
        boolean ok = got.equals(want) && got.size() == squares.length;
        check(ok, what, ok ? got.size() + " case(s) " + got : "attendu " + want + ", obtenu " + got);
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
     * Indique si un coup fait partie d'un ensemble de coups, pour le détail d'une vérification.
     *
     * @param moves ensemble de coups en notation
     * @param move  coup cherché, par exemple "F6-G6-F6"
     * @return par exemple "F6-G6-F6 présent"
     */
    static String presence(Set<String> moves, String move) {
        return move + (moves.contains(move) ? " présent" : " absent");
    }

    /**
     * Construit un plateau 12 x 12 comme s'il était reçu du serveur. Avec {@code --plateaux}, ce plateau initial,
     * avec le rouge qui doit jouer, sera écrit dans un fichier lors de la vérification suivante.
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

        StringBuilder rows = new StringBuilder();
        for (int i = 0; i < values.length; i++)
            rows.append(values[i]).append(i % 12 == 11 ? " \n" : " "); // format exact chargé avec succès par le serveur
        pendingBoard = rows.toString();
        pendingTurn = GameConnection.RED;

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
            out.add(name(i));
        return out.toArray(new String[0]);
    }

    /** Lecture du plateau (CP1-01) : positions de départ de l'énoncé, G1 (indice 138) et F12 (indice 5). */
    static void boardReading() {
        final int RED = GameConnection.RED, BLACK = GameConnection.BLACK;
        Board b = board("G1", "F12", "A12", "L1");

        check(b.pawn[RED] == 138, "position du pion rouge", "indice " + b.pawn[RED] + " = " + name(b.pawn[RED]));
        check(b.pawn[BLACK] == 5, "position du pion noir", "indice " + b.pawn[BLACK] + " = " + name(b.pawn[BLACK]));
        check(b.destroyed == 2, "nombre de cases détruites", String.valueOf(b.destroyed));
        check(b.cells[0] == Board.DESTROYED && b.cells[1] == Board.EMPTY, "contenu des cases",
                "A12 = " + b.cells[0] + ", B12 = " + b.cells[1]);

        checkRejected(() -> new Board(12, 12, "0 0 3"), "plateau trop court refusé");
        checkRejected(() -> new Board(12, 12, "7 " + "0 ".repeat(142) + "3"), "valeur de case inconnue refusée");
        checkRejected(() -> new Board(12, 12, "0 ".repeat(144)), "plateau sans pion refusé");
    }

    /** Lecture et écriture des coups (CP1-02) : formats acceptés, coup factice, aller-retour, coups invalides. */
    static void moveNotation() {
        Move m = new Move(138, 112, 2); // G1, E3, C12
        for (String text : new String[] {"G1-E3-C12", "G1E3C12", " g1-e3-c12\n", "G1 - E3 - C12"}) {
            Move got = Move.parse(text, B12);
            check(m.equals(got), "lecture de \"" + text.strip() + "\"", String.valueOf(got));
        }
        check(m.notation(B12).equals("G1-E3-C12"), "écriture", m.notation(B12));
        check(Move.parse("A8-A8", B12) == null, "coup factice A8-A8 ignoré");
        check(name(0).equals("A12") && name(143).equals("L1"), "noms des coins",
                "indice 0 = " + name(0) + ", indice 143 = " + name(143));

        int wrong = -1;
        for (int sq = 0; sq < 144; sq++)
            if (sq(name(sq)) != sq)
                wrong = sq;
        check(wrong < 0, "aller-retour indice, nom, indice sur les 144 cases", wrong < 0 ? "" : "erreur à l'indice " + wrong);

        for (String bad : new String[] {"M1-A1-A2", "A13-A1-A2", "A0-A1-A2", "A1-A2-A3-A4", "G1-E3", "A1", "bonjour", ""})
            checkRejected(() -> Move.parse(bad, B12), "coup invalide \"" + bad + "\" refusé");
    }

    /** Application et annulation des coups (CP1-03). */
    static void playUndo() {
        final int RED = GameConnection.RED, BLACK = GameConnection.BLACK;
        Board b = board("G1", "F12");
        int[] initial = b.cells.clone();
        Move red = Move.parse("G1-G4-F9", b), black = Move.parse("F12-C9-G1", b);

        b.play(red);
        check(b.cells[sq("G1")] == Board.EMPTY && b.cells[sq("G4")] == Board.RED_PAWN && b.pawn[RED] == sq("G4"),
                "play G1-G4-F9 : déplacement du pion rouge", "pion rouge en " + name(b.pawn[RED]));
        check(b.cells[sq("F9")] == Board.DESTROYED && b.destroyed == 1, "play G1-G4-F9 : case détruite",
                b.destroyed + " case(s) détruite(s)");

        b.play(black); // détruit la case que le pion rouge vient de quitter
        check(b.pawn[BLACK] == sq("C9") && b.cells[sq("G1")] == Board.DESTROYED && b.destroyed == 2,
                "play F12-C9-G1 : coup du noir", "pion noir en " + name(b.pawn[BLACK]) + ", "
                        + b.destroyed + " case(s) détruite(s)");

        b.undo(black);
        b.undo(red);
        check(Arrays.equals(b.cells, initial) && b.destroyed == 0 && b.pawn[RED] == sq("G1")
                && b.pawn[BLACK] == sq("F12"), "undo des deux coups : plateau initial retrouvé",
                "rouge en " + name(b.pawn[RED]) + ", noir en " + name(b.pawn[BLACK]) + ", "
                        + b.destroyed + " case(s) détruite(s)");
    }

    /** Déplacements (CP1-04) : figures 2 (a) et 2 (b) de l'énoncé transposées autour de F6, coins, bords. */
    static void destinations() {
        final int RED = GameConnection.RED;
        checkSquares(MoveGenerator.destinations(board("F6", "L12"), RED),
                "F7 F8 F9 F5 F4 F3 E6 D6 C6 G6 H6 I6 E7 D8 C9 G7 H8 I9 E5 D4 C3 G5 H4 I3",
                "figure 2 (a), pion en F6");
        checkSquares(MoveGenerator.destinations(board("F6", "L12", "E7", "G6", "H4", "C3"), RED),
                "F7 F8 F9 G7 H8 I9 E6 D6 C6 E5 D4 F5 F4 F3 G5",
                "figure 2 (b), les cases détruites bloquent");
        checkSquares(MoveGenerator.destinations(board("A1", "L12"), RED),
                "A2 A3 A4 B1 C1 D1 B2 C3 D4", "coin A1");
        checkSquares(MoveGenerator.destinations(board("L12", "A1"), RED),
                "L11 L10 L9 K12 J12 I12 K11 J10 I9", "coin L12");
        checkSquares(MoveGenerator.destinations(board("A6", "L12"), RED),
                "A7 A8 A9 A5 A4 A3 B6 C6 D6 B7 C8 D9 B5 C4 D3", "bord gauche");
        checkSquares(MoveGenerator.destinations(board("F6", "F8", "E7", "G6", "H4", "C3"), RED),
                "F7 G7 H8 I9 E6 D6 C6 E5 D4 F5 F4 F3 G5", "le pion adverse en F8 bloque");
        checkSquares(MoveGenerator.destinations(board("A1", "L12", "A2", "B1", "C3"), RED),
                "B2", "pion presque isolé");
        checkSquares(MoveGenerator.destinations(board("A1", "L12", "A2", "B1", "B2"), RED),
                "", "pion isolé");
        checkSquares(MoveGenerator.destinations(board("A1", "B2", "A2", "B1"), RED),
                "", "pion isolé par le pion adverse");
    }

    /** Cases à détruire (CP1-05) : figure 3 de l'énoncé autour du pion noir en F6, limites de phase, replis. */
    static void targets() {
        final int BLACK = GameConnection.BLACK;
        String dist1 = "E7 F7 G7 E6 G6 E5 F5 G5", dist2 = "D8 F8 H8 D6 H6 D4 F4 H4";
        String dist3 = "C9 F9 I9 C6 I6 C3 F3 I3";

        checkSquares(MoveGenerator.targets(board("L1", "F6"), BLACK), dist3, "figure 3 (a), phase 1 : distance 3");
        checkSquares(MoveGenerator.targets(board("L1", "F6", filler(9)), BLACK), dist3, "9 cases détruites : encore phase 1");
        checkSquares(MoveGenerator.targets(board("L1", "F6", filler(10)), BLACK), dist2, "figure 3 (b), phase 2 : distance 2");
        checkSquares(MoveGenerator.targets(board("L1", "F6", filler(19)), BLACK), dist2, "19 cases détruites : encore phase 2");
        checkSquares(MoveGenerator.targets(board("L1", "F6", filler(20)), BLACK), dist1 + " " + dist2,
                "figure 3 (c), phase 3 : distance 1 ou 2");

        checkSquares(MoveGenerator.targets(board("F9", "F6", "C9", "I3"), BLACK), "F3 I9 C6 I6 C3",
                "cases occupées ou détruites exclues");
        checkSquares(MoveGenerator.targets(board("L1", "F6", dist3.split(" ")), BLACK), dist2,
                "phase 1, repli sur la distance 2");
        checkSquares(MoveGenerator.targets(board("L1", "A1"), BLACK), "A4 D4 D1", "pion adverse dans un coin");
        checkSquares(MoveGenerator.targets(board("L1", "A1", "A4", "D4", "D1", "A3", "C3", "C1"), BLACK), "A2 B2 B1",
                "phase 1, repli sur la distance 1");
        checkSquares(MoveGenerator.targets(board("L1", "A1", filler(10, "A3", "C3", "C1")), BLACK), "A2 B2 B1",
                "phase 2, repli sur la distance 1");
        checkSquares(MoveGenerator.targets(board("L1", "F6", "F7"), BLACK), dist3,
                "une case détruite entre les deux ne protège pas la cible");
    }

    /** Coups complets (CP1-06), dont une position vérifiée contre le serveur. */
    static void moves() {
        final int RED = GameConnection.RED, BLACK = GameConnection.BLACK;

        // Position initiale : 15 déplacements, 5 cibles à distance 3 de F12 (C12 I12 F9 C9 I9)
        List<Move> initial = MoveGenerator.moves(board("G1", "F12"), RED);
        check(initial.size() == 75 && notations(initial).size() == 75, "position initiale : 75 coups distincts",
                initial.size() + " coups, dont " + notations(initial).size() + " distincts");

        // La case quittée est destructible, la case d'arrivée ne l'est pas
        Set<String> m = notations(MoveGenerator.moves(board("F6", "F9"), RED));
        check(m.contains("F6-G6-F6") && m.contains("F6-I6-F6"), "la case quittée est destructible",
                presence(m, "F6-G6-F6") + ", " + presence(m, "F6-I6-F6"));
        check(!m.contains("F6-I6-I6") && m.contains("F6-G6-I6"), "la case d'arrivée n'est pas destructible",
                presence(m, "F6-I6-I6") + ", " + presence(m, "F6-G6-I6"));

        // Position vérifiée contre le serveur (19 cases détruites, phase 2) : B4 est la seule cible à distance 2
        // du pion rouge une fois le pion noir soulevé, donc tout déplacement vers B4 est refusé par le serveur.
        Board b = board("B2", "B3", "C12", "C4", "F6", "A1", "F12", "B1", "D9", "F1", "D3", "G1", "C3", "E1",
                "D4", "E2", "E3", "D2", "A4", "C2", "B5");
        pendingTurn = BLACK; // dans cette position, c'est au noir de jouer
        Set<String> got = notations(MoveGenerator.moves(b, BLACK));
        check(got.equals(Set.of("B3-A2-B4", "B3-A3-B4")),
                "déplacement vers la seule cible interdit (vérifié contre le serveur)", got.toString());

        List<Move> none = MoveGenerator.moves(board("A1", "L12", "A2", "B1", "B2"), RED);
        check(none.isEmpty(), "pion isolé : aucun coup", none.size() + " coup(s)");
    }

    /**
     * Parties aléatoires complètes (CP1-07) : à chaque position, chaque coup généré respecte les règles ; à la fin,
     * undo ramène au plateau initial. La graine est fixe pour que les résultats soient reproductibles. En mode debug,
     * affiche aussi des statistiques utiles pour l'IA, comme le nombre moyen de coups possibles par position.
     */
    static void randomGames() {
        Random rnd = new Random(2026);
        int games = 300, positions = 0, totalMoves = 0, maxMoves = 0, plies = 0, maxDestroyed = 0;
        String illegal = null;
        boolean duplicates = false, undoOk = true, mobilityOk = true;

        for (int game = 0; game < games; game++) {
            Board b = board("G1", "F12");
            int[] initial = b.cells.clone();
            Deque<Move> played = new ArrayDeque<>();
            for (int player = GameConnection.RED; ; player = 1 - player) {
                List<Move> moves = MoveGenerator.moves(b, player);
                if (moves.isEmpty())
                    break;
                positions++;
                totalMoves += moves.size();
                maxMoves = Math.max(maxMoves, moves.size());

                Set<Integer> dests = new HashSet<>();
                for (int d : MoveGenerator.destinations(b, player))
                    dests.add(d);
                for (Move m : moves) {
                    boolean legal = m.from() == b.pawn[player] && dests.contains(m.to()) && m.destroy() != m.to()
                            && (b.cells[m.destroy()] == Board.EMPTY || m.destroy() == m.from());
                    if (!legal && illegal == null)
                        illegal = m.notation(b) + " (partie " + game + ", " + b.destroyed + " cases détruites)";
                }
                duplicates |= new HashSet<>(moves).size() != moves.size();
                for (int p : new int[] {GameConnection.RED, GameConnection.BLACK})
                    mobilityOk &= MoveGenerator.mobility(b, p) == MoveGenerator.destinations(b, p).length;

                Move m = moves.get(rnd.nextInt(moves.size()));
                b.play(m);
                played.push(m);
                plies++;
            }
            maxDestroyed = Math.max(maxDestroyed, b.destroyed);
            while (!played.isEmpty())
                b.undo(played.pop());
            undoOk &= Arrays.equals(b.cells, initial) && b.destroyed == 0
                    && b.pawn[GameConnection.RED] == sq("G1") && b.pawn[GameConnection.BLACK] == sq("F12");
        }

        pendingBoard = null; // aucune position particulière à montrer dans le serveur
        check(illegal == null, "chaque coup généré respecte les règles",
                illegal == null ? totalMoves + " coups vérifiés dans " + positions + " positions" : "coup illégal " + illegal);
        check(!duplicates, "aucun coup en double");
        check(mobilityOk, "mobility égale au nombre de cases d'arrivée, pour les deux joueurs", positions + " positions");
        check(undoOk, "undo ramène au plateau initial", games + " parties");
        check(maxDestroyed >= 20, "la phase 3 est atteinte", "jusqu'à " + maxDestroyed + " cases détruites");
        if (debug)
            System.out.printf("   Statistiques : %.1f demi-coups par partie, %.0f coups possibles par position en "
                    + "moyenne (au plus %d)%n", (double) plies / games, (double) totalMoves / positions, maxMoves);
    }

    /** Fonction d'évaluation (CP1-08) : positions perdues et gagnées, différence de mobilité. */
    static void evaluation() {
        final int RED = GameConnection.RED, BLACK = GameConnection.BLACK;
        Board b = board("A1", "L12", "A2", "B1", "B2");
        int evalRed = Evaluator.evaluate(b, RED), evalBlack = Evaluator.evaluate(b, BLACK);
        check(evalRed == -Evaluator.WIN, "rouge isolé : position perdue pour rouge", "obtenu " + evalRed);
        check(evalBlack == Evaluator.WIN, "rouge isolé : position gagnée pour noir", "obtenu " + evalBlack);

        b = board("L12", "A1", "A2", "B1", "B2");
        evalBlack = Evaluator.evaluate(b, BLACK);
        check(evalBlack == -Evaluator.WIN, "noir isolé : position perdue pour noir", "obtenu " + evalBlack);

        b = board("G1", "F12");
        evalRed = Evaluator.evaluate(b, RED);
        evalBlack = Evaluator.evaluate(b, BLACK);
        check(evalRed == 0, "position de départ symétrique : 0 pour le rouge", "obtenu " + evalRed);
        check(evalBlack == 0, "position de départ symétrique : 0 pour le noir", "obtenu " + evalBlack);

        b = board("A1", "F6"); // rouge dans un coin : 9 déplacements, noir au centre : 24
        evalRed = Evaluator.evaluate(b, RED);
        evalBlack = Evaluator.evaluate(b, BLACK);
        check(evalRed == -15 && evalBlack == 15, "mobilité du joueur moins celle de l'adversaire",
                "rouge " + evalRed + ", noir " + evalBlack);

        // Noir en A1 bloqué par A2, B1 et le pion rouge en B2 : le rouge doit bouger et lui libère B2. En phase 1, il
        // ne peut détruire qu'à distance 3 de A1, donc aucun coup rouge ne bloque vraiment le noir.
        b = board("B2", "A1", "A2", "B1");
        boolean blocks = false;
        for (Move m : MoveGenerator.moves(b, RED)) {
            b.play(m);
            blocks |= MoveGenerator.moves(b, BLACK).isEmpty();
            b.undo(m);
        }
        evalRed = Evaluator.evaluate(b, RED);
        evalBlack = Evaluator.evaluate(b, BLACK);
        check(!blocks && evalRed > 0 && evalRed < Evaluator.WIN && evalBlack == -evalRed,
                "pion bloqué par le pion adverse : pas encore perdu", "rouge " + evalRed + ", noir " + evalBlack
                        + (blocks ? ", un coup rouge bloque le noir" : ""));
    }

    /** Recherche du meilleur coup : {@link AlphaBeta#bestMoveMinimax} ou {@link AlphaBeta#bestMove}. */
    interface Search {
        Move best(Board b, int player, int depth);
    }

    /**
     * Recherche à profondeur fixe (CP1-09, CP1-10) : coup valide, plateau intact, coup gagnant trouvé, piège évité,
     * cas limites.
     *
     * @param s la recherche testée
     */
    static void search(Search s) {
        final int RED = GameConnection.RED, BLACK = GameConnection.BLACK;

        Board b = board("G1", "F12");
        int[] initial = b.cells.clone();
        Move best = s.best(b, RED, 1);
        check(MoveGenerator.moves(b, RED).contains(best), "profondeur 1 : coup valide au départ",
                best == null ? "null" : best.notation(b));
        check(Arrays.equals(b.cells, initial) && b.destroyed == 0 && b.pawn[RED] == sq("G1")
                && b.pawn[BLACK] == sq("F12"), "profondeur 1 : plateau intact après la recherche");

        // Le pion qui joue, en A1, n'a qu'un déplacement, vers B2 : recherche courte
        for (int player : new int[] {RED, BLACK}) {
            b = player == RED ? board("A1", "L12", "A2", "B1", "C3") : board("L12", "A1", "A2", "B1", "C3");
            pendingTurn = player;
            initial = b.cells.clone();
            best = s.best(b, player, 2);
            String who = player == RED ? "rouge" : "noir";
            check(MoveGenerator.moves(b, player).contains(best), who + ", profondeur 2 : coup valide",
                    best == null ? "null" : best.notation(b));
            check(Arrays.equals(b.cells, initial) && b.destroyed == 3 && b.pawn[player] == sq("A1")
                    && b.pawn[1 - player] == sq("L12"), who + ", profondeur 2 : plateau intact après la recherche");
        }

        // Le pion adverse en A12 ne peut sortir que par B11 : y poser son pion (depuis D9) l'isole
        for (int player : new int[] {RED, BLACK})
            for (int depth = 1; depth <= 2; depth++) {
                b = player == RED ? board("D9", "A12", "A11", "B12") : board("A12", "D9", "A11", "B12");
                pendingTurn = player;
                best = s.best(b, player, depth);
                check(best != null && best.to() == sq("B11"), (player == RED ? "rouge" : "noir") + ", profondeur "
                        + depth + " : coup gagnant trouvé", best == null ? "null" : best.notation(b));
            }

        // Tout est détruit sauf 6 cases. Rouge (D2) doit aller en C1 ; s'il détruit B1 ou B2, le noir (A1) bloque
        // ou détruit sa dernière sortie au coup suivant. La profondeur 1 tombe dans le piège, la profondeur 2 l'évite.
        for (int depth = 2; depth <= 4; depth++) { // à 4, le tri des coups (T-01) tourne sous la racine
            b = trapBoard();
            best = s.best(b, RED, depth);
            check(best != null && best.notation(b).equals("D2-C1-A3"), "profondeur " + depth
                    + " : évite le coup après lequel l'adversaire l'isole", best == null ? "null" : best.notation(b));
        }

        check(s.best(board("A1", "L12", "A2", "B1", "B2"), RED, 2) == null, "rouge isolé : aucun coup");
        check(s.best(board("L12", "A1", "A2", "B1", "B2"), BLACK, 2) == null, "noir isolé : aucun coup");
        checkRejected(() -> s.best(board("G1", "F12"), RED, 0), "profondeur 0 refusée");
    }

    /**
     * Position piège : tout est détruit sauf 6 cases, rouge en D2 et noir en A1. Le seul bon coup est D2-C1-A3.
     *
     * @return le plateau, avec le rouge au trait
     */
    static Board trapBoard() {
        List<String> trap = new ArrayList<>();
        for (int sq = 0; sq < 144; sq++)
            if (!List.of("A1", "A3", "B1", "B2", "C1", "D2").contains(name(sq)))
                trap.add(name(sq));
        return board("D2", "A1", trap.toArray(new String[0]));
    }

    /**
     * Approfondissement itératif borné par le temps (CP2-01, CP2-02) : un coup valide est toujours rendu, dans le
     * temps permis, sans abîmer le plateau ; la recherche s'arrête d'elle-même quand l'issue est certaine.
     */
    static void timedSearch() {
        final int RED = GameConnection.RED;
        long t5000 = Client.searchTime(5000), t1000 = Client.searchTime(1000), t100 = Client.searchTime(100);
        check(t5000 == 4_500_000_000L && t1000 == 850_000_000L && t100 == 20_000_000L,
                "temps de recherche : réserve de 10 %, d'au moins 150 ms, et 20 ms au minimum",
                "5000 ms -> " + t5000 / 1_000_000 + " ms, 1000 -> " + t1000 / 1_000_000 + ", 100 -> " + t100 / 1_000_000);

        Board b = board("G1", "F12");
        int[] initial = b.cells.clone();
        List<Move> legal = MoveGenerator.moves(b, RED);

        Move m = AlphaBeta.bestMoveUntil(b, RED, System.nanoTime() - 1);
        check(legal.contains(m), "échéance déjà passée : un coup valide quand même",
                (m == null ? "null" : m.notation(b)) + ", profondeur " + AlphaBeta.depthReached);

        for (int ms : new int[] {50, 300, 1000}) {
            long start = System.nanoTime();
            m = AlphaBeta.bestMoveUntil(b, RED, start + ms * 1_000_000L);
            long took = (System.nanoTime() - start) / 1_000_000;
            check(legal.contains(m) && took <= ms + 30 && AlphaBeta.depthReached >= 1, ms + " ms permis : coup valide"
                    + " rendu à temps", took + " ms, profondeur " + AlphaBeta.depthReached + ", " + AlphaBeta.nodes
                    + " noeuds");
            check(Arrays.equals(b.cells, initial) && b.destroyed == 0 && b.pawn[RED] == sq("G1"),
                    ms + " ms permis : plateau intact après l'interruption");
        }

        b = board("D9", "A12", "A11", "B12");
        long start = System.nanoTime();
        m = AlphaBeta.bestMoveUntil(b, RED, start + 3_000_000_000L);
        long took = (System.nanoTime() - start) / 1_000_000;
        check(m != null && m.to() == sq("B11") && took < 1000, "victoire en un coup : trouvée sans attendre les 3 s",
                (m == null ? "null" : m.notation(b)) + " en " + took + " ms, profondeur " + AlphaBeta.depthReached);

        b = trapBoard();
        start = System.nanoTime();
        m = AlphaBeta.bestMoveUntil(b, RED, start + 3_000_000_000L);
        took = (System.nanoTime() - start) / 1_000_000;
        check(m != null && m.notation(b).equals("D2-C1-A3") && took < 1000, "fin de partie : piège évité, recherche "
                + "arrêtée quand toutes les cases libres sont jouées", (m == null ? "null" : m.notation(b)) + " en "
                + took + " ms, profondeur " + AlphaBeta.depthReached);
    }

    /**
     * Table de transposition (T-04) : la clé de Zobrist mise à jour par play et undo est celle qu'on obtient en
     * relisant le plateau, et une fin de partie relue dans la table garde sa valeur. Que la table ne change pas le
     * coup choisi à profondeur égale est vérifié par le groupe CP1-10 : alpha-bêta, avec la table, choisit le même
     * coup que Minimax, qui n'en a pas.
     */
    static void transpositions() {
        Random rnd = new Random(2026);
        boolean same = true, restored = true;
        Set<Long> hashes = new HashSet<>();
        Set<String> distinct = new HashSet<>(); // deux parties peuvent passer par la même position
        int positions = 0;
        for (int game = 0; game < 20; game++) {
            Board b = board("G1", "F12");
            long initial = b.hash;
            Deque<Move> played = new ArrayDeque<>();
            for (int player = GameConnection.RED; ; player = 1 - player) {
                List<Move> moves = MoveGenerator.moves(b, player);
                if (moves.isEmpty())
                    break;
                Move m = moves.get(rnd.nextInt(moves.size()));
                b.play(m);
                played.push(m);
                same &= b.hash == new Board(12, 12, Arrays.toString(b.cells).replaceAll("[\\[\\],]", "")).hash;
                hashes.add(b.hash);
                distinct.add(Arrays.toString(b.cells));
                positions++;
            }
            while (!played.isEmpty())
                b.undo(played.pop());
            restored &= b.hash == initial;
        }
        pendingBoard = null;
        check(same, "clé mise à jour par play identique à celle du plateau relu", positions + " positions");
        check(restored, "undo rend la clé initiale", "20 parties");
        check(hashes.size() == distinct.size(), "positions différentes, clés différentes",
                distinct.size() + " positions distinctes, " + hashes.size() + " clés distinctes");

        // La même fin de partie cherchée deux fois : la deuxième recherche relit, avec moins de profondeur restante,
        // des valeurs de fin de partie rangées par la première, ce qui exerce leur conversion (toTable, fromTable)
        Board b = trapBoard();
        AlphaBeta.bestMove(b, GameConnection.RED, 1); // une recherche à profondeur fixe vide la table
        Move first = AlphaBeta.bestMoveUntil(b, GameConnection.RED, System.nanoTime() + 3_000_000_000L);
        int firstValue = AlphaBeta.value, firstDepth = AlphaBeta.depthReached;
        Move again = AlphaBeta.bestMoveUntil(b, GameConnection.RED, System.nanoTime() + 3_000_000_000L);
        check(first != null && first.equals(again) && AlphaBeta.value == firstValue
                        && Math.abs(firstValue) >= Evaluator.WIN, // issue décidée : valeur de fin de partie
                "fin de partie cherchée deux fois avec la table : même coup, même valeur", (first == null ? "null"
                        : first.notation(b)) + " valeur " + firstValue + " profondeur "
                        + firstDepth + ", puis " + (again == null ? "null" : again.notation(b)) + " valeur "
                        + AlphaBeta.value + " profondeur " + AlphaBeta.depthReached);
    }

    /**
     * Vérification du coup adverse (CP2-03) : un coup légal est accepté et appliqué ; un coup illégal est détecté
     * sans planter, appliqué seulement s'il déplace le pion adverse (le serveur fait foi) ; un coup illisible est
     * refusé avec IllegalArgumentException, que le client attrape.
     */
    static void opponentMove() {
        final int BLACK = GameConnection.BLACK;
        Board b = board("G1", "F12");
        boolean ok = Client.playOpponentMove(b, "F12 - F11 - G4", BLACK);
        check(ok && b.pawn[BLACK] == sq("F11") && b.cells[sq("G4")] == Board.DESTROYED,
                "coup légal accepté et appliqué", "noir en " + name(b.pawn[BLACK]));

        // Phase 1 : il faut détruire à distance 3 du pion rouge (G1), G2 est à distance 1
        b = board("G1", "F12");
        ok = Client.playOpponentMove(b, "F12 - F11 - G2", BLACK);
        check(!ok && b.pawn[BLACK] == sq("F11") && b.cells[sq("G2")] == Board.DESTROYED,
                "destruction illégale détectée, coup appliqué comme le serveur l'a fait",
                "noir en " + name(b.pawn[BLACK]));

        b = board("G1", "F12");
        int[] initial = b.cells.clone();
        ok = Client.playOpponentMove(b, "A1 - A2 - A3", BLACK);
        check(!ok && Arrays.equals(b.cells, initial) && b.pawn[BLACK] == sq("F12"),
                "coup qui ne part pas du pion adverse détecté, plateau inchangé");

        check(Client.playOpponentMove(board("G1", "F12"), "A8-A8", BLACK), "coup factice A8-A8 accepté");
        checkRejected(() -> Client.playOpponentMove(board("G1", "F12"), "bonjour", BLACK), "coup illisible refusé");
    }

    /**
     * Territoire (T-02) : la colonne F détruite sépare le plateau en deux zones, A à E (60 cases, rouge en A1) et G à
     * L (72 cases, noir en L12). Chaque pion atteint toute sa zone et rien de l'autre.
     */
    static void territory() {
        final int RED = GameConnection.RED, BLACK = GameConnection.BLACK;
        String[] wall = new String[12];
        for (int r = 1; r <= 12; r++)
            wall[r - 1] = "F" + r;
        Board b = board("A1", "L12", wall);
        int red = Evaluator.territory(b, RED), black = Evaluator.territory(b, BLACK);
        check(red == -12 && black == 12, "zones séparées : différence de taille", "rouge " + red + ", noir " + black);
        Board start = board("G1", "F12");
        check(Evaluator.territory(start, RED) == -Evaluator.territory(start, BLACK), "même valeur, signe opposé",
                "rouge " + Evaluator.territory(start, RED));
    }

    /**
     * Reprise après un message 4 (CP2-04) : le coup refusé est annulé, et les coups de remplacement successifs ne
     * redonnent jamais un coup déjà refusé.
     */
    static void refusedMove() {
        final int RED = GameConnection.RED;
        Board b = board("G1", "F12");
        int[] initial = b.cells.clone();
        Client.refused.clear();
        Client.lastMove = MoveGenerator.moves(b, RED).get(0);
        b.play(Client.lastMove);
        Set<Move> seen = new HashSet<>(Set.of(Client.lastMove));
        boolean fresh = true;
        for (int i = 0; i < 3; i++) {
            Move next = Client.replacement(b, RED);
            fresh &= next != null && seen.add(next) && Arrays.equals(b.cells, initial) && b.pawn[RED] == sq("G1");
            if (next == null)
                break;
            Client.lastMove = next;
            b.play(next);
        }
        check(fresh, "plateau remis en arrière, jamais un coup déjà refusé", Client.refused.size() + " refus");
        Client.refused.clear();
        Client.lastMove = null;
    }

    /**
     * Alpha-bêta choisit le même coup que Minimax à profondeur égale (CP1-10), en explorant moins de positions, sur
     * des positions prises dans des parties aléatoires. La profondeur 3 est réservée aux positions avec peu de coups,
     * où Minimax reste rapide.
     */
    static void sameAsMinimax() {
        Random rnd = new Random(2026);
        int searches = 0;
        long abNs = 0, mmNs = 0, abNodes = 0, mmNodes = 0;
        boolean more = false; // alpha-bêta a exploré plus de positions que Minimax sur une recherche
        String diff = null;
        for (int game = 0; game < 4; game++) {
            Board b = board("G1", "F12");
            for (int player = GameConnection.RED, ply = 0; ; player = 1 - player, ply++) {
                List<Move> moves = MoveGenerator.moves(b, player);
                if (moves.isEmpty())
                    break;
                for (int depth = 1; ply % 4 == 0 && depth <= (moves.size() <= 40 ? 3 : 2); depth++) {
                    long start = System.nanoTime();
                    Move ab = AlphaBeta.bestMove(b, player, depth);
                    long mid = System.nanoTime(), nodes = AlphaBeta.nodes;
                    Move mm = AlphaBeta.bestMoveMinimax(b, player, depth);
                    abNs += mid - start;
                    mmNs += System.nanoTime() - mid;
                    abNodes += nodes;
                    mmNodes += AlphaBeta.nodes;
                    more |= nodes > AlphaBeta.nodes;
                    searches++;
                    if (!ab.equals(mm) && diff == null)
                        diff = "partie " + game + ", demi-coup " + ply + ", profondeur " + depth + " : alpha-bêta "
                                + ab.notation(b) + ", Minimax " + mm.notation(b);
                }
                b.play(moves.get(rnd.nextInt(moves.size())));
            }
        }
        pendingBoard = null; // positions de parties aléatoires : rien à montrer dans le serveur
        check(diff == null, "même coup que Minimax", diff != null ? diff : searches + " recherches, alpha-bêta "
                + abNs / 1_000_000 + " ms, Minimax " + mmNs / 1_000_000 + " ms");
        check(!more && abNodes < mmNodes, "moins de positions explorées que Minimax", "alpha-bêta " + abNodes
                + " noeuds, Minimax " + mmNodes + " (" + 100 * abNodes / mmNodes + " %)");
    }

    /** Affichage du plateau (CP1-12) : lettres des colonnes, rangée 12 en premier, symbole de chaque case. */
    static void boardDisplay() {
        List<String> lines = board("G1", "F12", "A12", "L1").toString().lines().toList();
        check(lines.size() == 13 && lines.get(0).equals("   A B C D E F G H I J K L")
                        && lines.get(1).equals("12 # . . . . N . . . . . .")
                        && lines.get(12).equals(" 1 . . . . . . R . . . . #"),
                "en-tête, rangée 12 et rangée 1", "\n" + String.join("\n", lines));
    }
}

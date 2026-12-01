import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Choix du coup à jouer : algorithme Minimax avec élagage alpha-bêta, à profondeur fixe ({@link #bestMove}) ou par
 * approfondissement itératif borné par le temps permis ({@link #bestMoveUntil}).
 *
 * <p>Dépendances : {@link MoveGenerator} pour les coups possibles, {@link Evaluator} pour évaluer les feuilles de
 * l'arbre. Une recherche travaille sur un seul {@link Board}, modifié avec {@link Board#play} et {@link Board#undo}.
 *
 * <p>Recherche sur plusieurs fils (T-06, « Lazy SMP ») : {@link #bestMoveUntil} lance une recherche par processeur
 * disponible, moins un. Chacune a sa copie du plateau et ses coups killer ; toutes partagent la table de
 * transposition. Les fils d'aide remplissent la table de positions déjà évaluées, ce qui fait aller plus loin le fil
 * principal dans le même temps.
 *
 * <p>Labo Isolation - GR03 - Équipe 307
 *
 * @author Amine Dahmane
 * @author Eliott Demers-Gagné
 * @author Mattias Gasparello
 */
final class AlphaBeta {

    /**
     * Nombre de positions explorées sous la racine par la dernière recherche, tous fils confondus. Il montre ce que
     * l'élagage économise : comparer sa valeur après {@link #bestMove} et après {@link #bestMoveMinimax}.
     */
    static long nodes;

    /** Profondeur de la dernière itération complète de {@link #bestMoveUntil}, en demi-coups (0 : aucune). */
    static int depthReached;

    /** Valeur du coup choisi par la dernière recherche complète, du point de vue du joueur qui cherche. */
    static int value;

    /**
     * Nombre de fils de {@link #bestMoveUntil} : un par processeur logique, moins un laissé au système, au serveur et
     * au réseau, pour que le fil principal ne soit jamais privé de processeur près de l'échéance.
     */
    static final int THREADS = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);

    /** Levée quand l'échéance est dépassée, pour remonter toute la récursion d'un coup (sans pile : plus rapide). */
    private static final class Timeout extends RuntimeException {
        Timeout() {
            super(null, null, false, false);
        }
    }

    private static final Timeout TIMEOUT = new Timeout();

    /**
     * Cherche le meilleur coup d'un joueur avec l'élagage alpha-bêta, sur un seul fil. Le coup choisi est le même
     * qu'avec {@link #bestMoveMinimax} à profondeur égale, mais beaucoup moins de positions sont explorées.
     *
     * @param b      position actuelle ; elle doit être identique au retour de la méthode
     * @param player joueur qui doit jouer
     * @param depth  profondeur de recherche, en demi-coups, au moins 1
     * @return le meilleur coup trouvé, ou {@code null} si player n'a aucun coup valide
     * @throws IllegalArgumentException si depth est inférieure à 1
     */
    static Move bestMove(Board b, int player, int depth) {
        return search(b, player, depth, true);
    }

    /**
     * Approfondissement itératif (CP2-02) : alpha-bêta à la profondeur 1, puis 2, 3, ... jusqu'à l'échéance
     * (CP2-01), sur {@link #THREADS} fils qui partagent la table de transposition. Le fil principal cherche sur b
     * lui-même, les autres sur une copie ; les fils d'indice impair commencent à la profondeur 2, pour que les fils
     * n'explorent pas tous les mêmes positions au même moment. Le coup retourné est celui du fil qui a terminé
     * l'itération la plus profonde (le fil principal en cas d'égalité).
     *
     * <p>Dans chaque fil, chaque itération explore d'abord le meilleur coup de la précédente, ce qui améliore
     * l'élagage. Quand l'échéance interrompt une itération, un coup qui y a battu ce premier coup est meilleur, prouvé
     * à une profondeur de plus : il est retenu (T-01). Sinon, c'est le coup de la dernière profondeur complète.
     *
     * <p>La recherche s'arrête avant l'échéance si le résultat est certain (victoire ou défaite forcée) ou si la
     * profondeur couvre toute la fin de la partie : chaque demi-coup détruit une case, la partie ne peut donc pas
     * durer plus de demi-coups qu'il n'y a de cases libres.
     *
     * @param b        position actuelle ; elle est identique au retour de la méthode, même après une interruption
     * @param player   joueur qui doit jouer
     * @param deadline échéance selon {@link System#nanoTime()} ; la méthode retourne au plus tard environ une
     *                 milliseconde après
     * @return le meilleur coup trouvé, toujours un coup valide même si l'échéance est déjà passée, ou {@code null}
     *         si player n'a aucun coup valide
     */
    static Move bestMoveUntil(Board b, int player, long deadline) {
        nodes = 0;
        depthReached = 0;
        List<Move> moves = MoveGenerator.moves(b, player);
        if (moves.isEmpty())
            return null;

        Search[] searches = new Search[THREADS];
        Thread[] helpers = new Thread[THREADS - 1];
        for (int i = 0; i < THREADS; i++)
            searches[i] = new Search(deadline);
        for (int i = 1; i < THREADS; i++) {
            Search s = searches[i];
            Board copy = new Board(b);
            List<Move> own = new ArrayList<>(moves);
            int first = 1 + i % 2;
            helpers[i - 1] = new Thread(() -> s.iterate(copy, player, own, first), "recherche-" + i);
            helpers[i - 1].setDaemon(true); // un fil d'aide ne doit jamais empêcher le client de se terminer
            helpers[i - 1].start();
        }

        Search main = searches[0];
        main.iterate(b, player, moves, 1);
        for (Search s : searches)
            s.stop = true; // le fil principal a fini : échéance atteinte, ou résultat certain
        for (Thread t : helpers) {
            try {
                t.join(50); // un fil d'aide s'arrête dans les 256 positions qui suivent ; ne jamais l'attendre plus
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        Search chosen = main;
        for (Search s : searches) {
            nodes += s.nodes;
            if (s.depthReached > chosen.depthReached && s.best != null)
                chosen = s;
        }
        depthReached = chosen.depthReached;
        value = chosen.value;
        return chosen.best;
    }

    /**
     * Échéance qui n'arrive jamais en pratique (dans 146 ans), pour les recherches à profondeur fixe.
     *
     * @return une échéance selon {@link System#nanoTime()}
     */
    private static long noDeadline() {
        return System.nanoTime() + Long.MAX_VALUE / 2;
    }

    /**
     * Même recherche sans élagage (Minimax, CP1-09). Elle sert de référence pour vérifier {@link #bestMove}.
     *
     * @param b      position actuelle ; elle doit être identique au retour de la méthode
     * @param player joueur qui doit jouer
     * @param depth  profondeur de recherche, en demi-coups, au moins 1
     * @return le meilleur coup trouvé, ou {@code null} si player n'a aucun coup valide
     * @throws IllegalArgumentException si depth est inférieure à 1
     */
    static Move bestMoveMinimax(Board b, int player, int depth) {
        return search(b, player, depth, false);
    }

    /**
     * Recherche à profondeur fixe, sans échéance, sur un seul fil, commune à Minimax et à alpha-bêta.
     *
     * @param b      position actuelle ; elle doit être identique au retour de la méthode
     * @param player joueur qui doit jouer
     * @param depth  profondeur de recherche, en demi-coups, au moins 1
     * @param prune  true pour l'élagage alpha-bêta, false pour Minimax
     * @return le meilleur coup trouvé, ou {@code null} si player n'a aucun coup valide
     * @throws IllegalArgumentException si depth est inférieure à 1
     */
    private static Move search(Board b, int player, int depth, boolean prune) {
        if (depth < 1)
            throw new IllegalArgumentException("La profondeur doit être au moins 1 : " + depth);
        clearTable();
        Search s = new Search(noDeadline());
        Move best = s.root(b, player, depth, MoveGenerator.moves(b, player), prune);
        nodes = s.nodes;
        value = s.value;
        return best;
    }

    /**
     * Une recherche, menée par un seul fil : son compteur de positions, son échéance, ses coups killer et son
     * résultat. La table de transposition, elle, est commune à tous les fils.
     */
    private static final class Search {

        /** Positions explorées par ce fil. */
        long nodes;

        /** Échéance, selon {@link System#nanoTime()}. */
        final long deadline;

        /** Mis à true par le fil principal pour arrêter ce fil avant l'échéance. */
        volatile boolean stop;

        /** Meilleur coup de l'itération en cours dans {@link #root}, dès que son premier coup est évalué ; sinon null. */
        Move rootBest;

        /** Coup retenu par {@link #iterate}, profondeur de sa dernière itération complète et valeur de son coup. */
        Move best;
        int depthReached, value;

        /**
         * Coups « killer » (T-01) : pour chaque profondeur restante, les deux derniers coups (forme {@link #packed})
         * qui ont provoqué une coupure. Dans les positions voisines, le pion au trait est sur la même case : le même
         * coup y est souvent valide et provoque souvent la même coupure. -1 : aucun.
         */
        final int[] killer = new int[2 * KILLER_DEPTHS];

        Search(long deadline) {
            this.deadline = deadline;
            Arrays.fill(killer, -1);
        }

        /**
         * Approfondissement itératif de ce fil, de la profondeur first jusqu'à l'échéance ou à un arrêt (voir
         * {@link AlphaBeta#bestMoveUntil}). Le résultat est rangé dans {@link #best}, {@link #depthReached} et
         * {@link #value}.
         *
         * @param b      plateau de ce fil ; il est identique au retour de la méthode, même après une interruption
         * @param player joueur qui doit jouer
         * @param moves  coups valides de player, au moins un ; la liste est réordonnée
         * @param first  première profondeur cherchée
         */
        void iterate(Board b, int player, List<Move> moves, int first) {
            best = moves.get(0); // coup de secours si la première profondeur elle-même n'a pas le temps de finir
            int free = b.cells.length - b.destroyed - 2;
            try {
                for (int depth = first; depth <= Math.max(1, free); depth++) {
                    moves.remove(best);
                    moves.add(0, best);
                    best = root(b, player, depth, moves, true);
                    depthReached = depth;
                    if (Math.abs(value) > Evaluator.WIN)
                        break; // fin de partie forcée trouvée avant l'horizon : chercher plus loin ne la changera pas
                }
            } catch (Timeout e) {
                if (rootBest != null) // premier coup évalué : rootBest est lui, ou un coup qui l'a battu
                    best = rootBest;
            }
        }

        /**
         * Racine de la recherche : essaie chaque coup dans l'ordre donné et garde le premier qui obtient le meilleur
         * score, rangé dans {@link #value}.
         *
         * @param b      position actuelle ; elle doit être identique au retour de la méthode
         * @param player joueur qui doit jouer
         * @param depth  profondeur de recherche, en demi-coups, au moins 1
         * @param moves  coups valides de player, dans l'ordre où les explorer
         * @param prune  true pour l'élagage alpha-bêta, false pour Minimax
         * @return le meilleur coup trouvé, ou {@code null} si moves est vide
         * @throws Timeout si l'échéance est dépassée ou la recherche arrêtée ; le plateau est alors remis dans son
         *                 état initial
         */
        Move root(Board b, int player, int depth, List<Move> moves, boolean prune) {
            Move best = null;
            int bestScore = Integer.MIN_VALUE;
            rootBest = null;
            for (Move m : moves) {
                b.play(m);
                int score;
                try {
                    // alpha = meilleur score trouvé : un coup qui ne peut pas faire mieux est abandonné au plus tôt
                    score = prune ? alphaBeta(b, false, player, depth - 1, bestScore, Integer.MAX_VALUE)
                            : minMax(b, false, player, depth - 1);
                } finally {
                    b.undo(m);
                }
                if (best == null || score > bestScore) {
                    best = rootBest = m;
                    bestScore = score;
                }
            }
            value = bestScore;
            return best;
        }

        /**
         * Minimax récursif à profondeur fixe.
         *
         * @param b      plateau actuel
         * @param isMax  true si c'est à player de jouer (noeud MAX), false si c'est à son adversaire (noeud MIN)
         * @param player joueur MAX, celui qui cherche son coup ; il ne change pas pendant la recherche
         * @param depth  profondeur restante, en demi-coups
         * @return la valeur de la position du point de vue de player
         */
        int minMax(Board b, boolean isMax, int player, int depth) {
            nodes++;
            int toMove = isMax ? player : 1 - player;
            // Feuille : les deux mobilités donnent l'évaluation et disent si le joueur au trait est bloqué, sans créer
            // tous les coups
            if (depth == 0) {
                int mine = MoveGenerator.mobility(b, player), theirs = MoveGenerator.mobility(b, 1 - player);
                if ((isMax ? mine : theirs) > 0)
                    return Evaluator.evaluate(b, player, mine, theirs);
            }
            List<Move> moves = MoveGenerator.moves(b, toMove);
            if (moves.isEmpty()) // le joueur au trait ne peut pas jouer et perd ; + depth : préférer la victoire la plus rapide
                return isMax ? -Evaluator.WIN - depth : Evaluator.WIN + depth;

            int best = isMax ? Integer.MIN_VALUE : Integer.MAX_VALUE;
            for (Move m : moves) {
                b.play(m);
                int score;
                try {
                    score = minMax(b, !isMax, player, depth - 1);
                } finally {
                    b.undo(m);
                }
                best = isMax ? Math.max(best, score) : Math.min(best, score);
            }
            return best;
        }

        /**
         * Minimax avec élagage alpha-bêta : les coups qui ne peuvent plus changer le résultat ne sont pas explorés.
         *
         * @param b      plateau actuel
         * @param isMax  true si c'est à player de jouer (noeud MAX), false si c'est à son adversaire (noeud MIN)
         * @param player joueur MAX, celui qui cherche son coup ; il ne change pas pendant la recherche
         * @param depth  profondeur restante, en demi-coups
         * @param alpha  meilleur score déjà garanti à MAX ailleurs dans l'arbre
         * @param beta   meilleur score déjà garanti à MIN ailleurs dans l'arbre
         * @return la valeur de {@link #minMax} si elle est strictement entre alpha et beta ; sinon une valeur au plus
         *         égale à alpha ou au moins égale à beta, du même côté que la valeur de minMax
         */
        int alphaBeta(Board b, boolean isMax, int player, int depth, int alpha, int beta) {
            // Échéance et arrêt vérifiés toutes les 256 positions : assez souvent pour s'arrêter à temps, sans ralentir
            if ((++nodes & 255) == 0 && (stop || System.nanoTime() - deadline > 0))
                throw TIMEOUT;
            int toMove = isMax ? player : 1 - player;
            // Mêmes feuilles et mêmes fins de partie que minMax, pour choisir les mêmes coups
            if (depth == 0) {
                int mine = MoveGenerator.mobility(b, player), theirs = MoveGenerator.mobility(b, 1 - player);
                if ((isMax ? mine : theirs) > 0)
                    return Evaluator.evaluate(b, player, mine, theirs);
            }

            // Table de transposition (T-04) : la clé distingue aussi le joueur au trait et le joueur MAX, car les
            // valeurs sont du point de vue de MAX
            long key = b.hash ^ (isMax ? MAX_TO_MOVE : 0) ^ (player == GameConnection.RED ? 0 : BLACK_IS_MAX);
            int slot = (int) key & (TABLE_SIZE - 1), hashMove = -1;
            long data = tableData[slot];
            if ((tableCheck[slot] ^ data) == key) { // entrée de cette position, écrite en entier (voir tableCheck)
                hashMove = (int) (data >>> 42) - 1;
                if ((int) (data >>> 32 & 0xFF) >= depth) {
                    int v = fromTable((int) data, depth), flag = (int) (data >>> 40 & 3);
                    if (flag == EXACT || flag == LOWER && v >= beta || flag == UPPER && v <= alpha)
                        return v;
                }
            }

            List<Move> moves = MoveGenerator.moves(b, toMove);
            if (moves.isEmpty())
                return isMax ? -Evaluator.WIN - depth : Evaluator.WIN + depth;

            // Le tri coûte une évaluation par coup : il ne se rentabilise que s'il reste assez de profondeur sous le
            // noeud
            if (depth >= 3)
                orderMoves(moves, b, player, isMax);

            // Devant : les deux coups « killer » de cette profondeur (T-01), puis, en premier, le meilleur coup trouvé
            // la dernière fois dans cette position. Ce sont ceux qui provoquent le plus souvent la coupure.
            int k = 2 * Math.min(depth, KILLER_DEPTHS - 1);
            promote(moves, b, killer[k + 1]);
            promote(moves, b, killer[k]);
            promote(moves, b, hashMove);

            int alpha0 = alpha, beta0 = beta;
            int best = isMax ? Integer.MIN_VALUE : Integer.MAX_VALUE;
            Move bestMove = null;
            for (Move m : moves) {
                b.play(m);
                int score;
                try {
                    score = alphaBeta(b, !isMax, player, depth - 1, alpha, beta);
                } finally {
                    b.undo(m);
                }
                if (isMax ? score > best : score < best) {
                    best = score;
                    bestMove = m;
                }
                if (isMax)
                    alpha = Math.max(alpha, best);
                else
                    beta = Math.min(beta, best);
                if (beta <= alpha) { // élagage : l'autre joueur a déjà mieux ailleurs et ne laissera pas la partie arriver ici
                    int p = packed(m, b);
                    if (killer[k] != p) {
                        killer[k + 1] = killer[k];
                        killer[k] = p;
                    }
                    break;
                }
            }

            // Remplace toujours l'entrée précédente : simple, et la plus récente sert le plus
            int flag = best <= alpha0 ? UPPER : best >= beta0 ? LOWER : EXACT;
            data = toTable(best, depth) & 0xFFFFFFFFL | (long) Math.min(depth, 255) << 32 | (long) flag << 40
                    | (long) (packed(bestMove, b) + 1) << 42;
            tableData[slot] = data;
            tableCheck[slot] = key ^ data;
            return best;
        }
    }

    /** Nombre d'entrées de la table de transposition (une puissance de 2) : 16 Mo. */
    private static final int TABLE_SIZE = 1 << 20;

    /**
     * Table de transposition partagée par tous les fils, sans verrou. Chaque entrée tient dans {@code tableData} :
     * valeur (bits 0 à 31), profondeur restante (32 à 39), sorte de valeur (40 et 41) et meilleur coup plus 1 (42 et
     * suivants, 0 : aucun). {@code tableCheck} contient la clé de la position combinée (ou exclusif) avec ces
     * données : une entrée à moitié écrite par un autre fil ne correspond plus à aucune clé et est ignorée, au lieu
     * de donner la valeur d'une autre position.
     */
    private static final long[] tableData = new long[TABLE_SIZE], tableCheck = new long[TABLE_SIZE];

    /** Sortes de valeur : exacte, borne inférieure (coupure beta), borne supérieure (aucun coup n'atteint alpha). */
    private static final int EXACT = 0, LOWER = 1, UPPER = 2;

    /** Nombres au hasard combinés à {@link Board#hash} : MAX au trait, et noir comme joueur MAX. */
    private static final long MAX_TO_MOVE = 0x9E3779B97F4A7C15L, BLACK_IS_MAX = 0xC2B2AE3D27D4EB4FL;

    /** Nombre de profondeurs restantes distinguées pour les coups killer ; les plus grandes partagent la dernière. */
    private static final int KILLER_DEPTHS = 64;

    /** Vide la table : les recherches à profondeur fixe partent de zéro et restent reproductibles. */
    private static void clearTable() {
        Arrays.fill(tableData, 0);
        Arrays.fill(tableCheck, 0);
    }

    /**
     * Place un coup en tête de liste s'il s'y trouve, sans changer l'ordre des autres.
     *
     * @param moves  coups valides
     * @param b      plateau, pour son nombre de cases
     * @param packed coup sous la forme {@link #packed}, ou -1 pour ne rien faire
     */
    private static void promote(List<Move> moves, Board b, int packed) {
        if (packed >= 0)
            for (int i = 1; i < moves.size(); i++)
                if (packed(moves.get(i), b) == packed) {
                    moves.add(0, moves.remove(i));
                    return;
                }
    }

    /**
     * Coup rangé dans un seul entier (la case de départ est toujours celle du pion au trait).
     *
     * @param m coup
     * @param b plateau, pour son nombre de cases
     * @return {@code to * nombre de cases + destroy}
     */
    private static int packed(Move m, Board b) {
        return m.to() * b.cells.length + m.destroy();
    }

    /**
     * Valeur à ranger dans la table. Une valeur de fin de partie ({@code WIN + profondeur restante}) dépend de la
     * profondeur restante au noeud ; on range plutôt la distance à la fin de partie, qui ne dépend que de la position.
     *
     * @param v     valeur de la position
     * @param depth profondeur restante au noeud
     * @return la valeur à ranger
     */
    private static int toTable(int v, int depth) {
        return v > Evaluator.WIN / 2 ? v - depth : v < -Evaluator.WIN / 2 ? v + depth : v;
    }

    /**
     * Inverse de {@link #toTable}, pour un noeud où il reste depth demi-coups.
     *
     * @param v     valeur rangée
     * @param depth profondeur restante au noeud
     * @return la valeur de la position
     */
    private static int fromTable(int v, int depth) {
        return v > Evaluator.WIN / 2 ? v + depth : v < -Evaluator.WIN / 2 ? v - depth : v;
    }

    /**
     * Ordonnancement des coups (T-01) : chaque coup est joué, la position obtenue est évaluée, puis le coup est
     * annulé ; les coups sont ensuite triés du plus prometteur au moins prometteur pour le joueur au trait. Essayer
     * le meilleur coup en premier provoque la coupure alpha-bêta plus tôt.
     *
     * @param moves  coups à trier, modifiés sur place
     * @param board  position actuelle ; elle est identique au retour de la méthode
     * @param player joueur MAX, du point de vue duquel les positions sont évaluées
     * @param isMax  true au noeud MAX (meilleure évaluation d'abord), false au noeud MIN (plus faible d'abord)
     */
    private static void orderMoves(List<Move> moves, Board board, int player, boolean isMax) {
        Map<Move , Integer> moveScores = new HashMap<>();
        for (Move m : moves) {
            board.play(m);

            try {
                moveScores.put(m, Evaluator.evaluate(board, player));
            } finally {
                board.undo(m);
            }
        }

        moves.sort((a,b) -> isMax ? Integer.compare(moveScores.get(b), moveScores.get(a)) : Integer.compare(moveScores.get(a), moveScores.get(b)));
    }
}

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Arbitre local (T-07) : fait jouer deux versions du client l'une contre l'autre, sans le serveur du cours, pour
 * comparer objectivement deux versions de l'IA. Exécution :
 * <pre>
 * java Build.java arena A.jar B.jar [parties] [ms par coup]
 * </pre>
 *
 * <p>L'arbitre parle le même protocole que le serveur (messages 0 à 5, voir le README) : chaque client est lancé avec
 * {@code java -jar}, comme lors de la correction, et joue toutes les parties sur la même connexion. Les couleurs
 * alternent : les parties 2k et 2k+1 partent de la même ouverture, A étant rouge dans l'une et noir dans l'autre.
 * La première paire part de la position de l'énoncé (G1, F12) ; les suivantes y ajoutent deux demi-coups au hasard
 * (graine fixe, donc reproductible), sinon deux IA déterministes rejoueraient toujours les mêmes parties.
 *
 * <p>Chaque coup est vérifié avec {@link MoveGenerator} : un coup invalide reçoit le message 4, et un coup reçu après
 * le temps permis (mesuré par l'arbitre, de l'envoi de la demande à la réception du coup) fait perdre la partie
 * (TIMEOUT). La console des clients est écrite dans {@code build/arena/}.
 */
class Arena {

    /** Un client : son processus, sa connexion et ses statistiques. */
    static final class Player {
        final String name;
        final Process process;
        final Socket socket;
        final BufferedReader in;
        final PrintWriter out;
        final Path log;
        int wins, winsAsRed, timeouts, invalid;
        long maxMs;

        Player(String name, Process process, Socket socket, Path log) throws IOException {
            this.name = name;
            this.process = process;
            this.socket = socket;
            this.log = log;
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
        }
    }

    /**
     * Lance les deux clients, joue les parties et affiche le bilan.
     *
     * @param args jar de la version A, jar de la version B, nombre de parties (10 par défaut), temps par coup en
     *             millisecondes (1000 par défaut)
     * @throws Exception si un client ne peut pas être lancé ou se déconnecte
     */
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("Usage : java Build.java arena A.jar B.jar [parties] [ms par coup]");
            System.exit(1);
        }
        int games = args.length > 2 ? Integer.parseInt(args[2]) : 10;
        int ms = args.length > 3 ? Integer.parseInt(args[3]) : 1000;
        Path logs = Files.createDirectories(Path.of("build", "arena"));
        Player[] players = new Player[2];

        try (ServerSocket server = new ServerSocket(0)) {
            server.setSoTimeout(30_000); // un client qui ne démarre pas ne bloque pas l'arbitre indéfiniment
            for (int i = 0; i < 2; i++) {
                String name = (i == 0 ? "A " : "B ") + Path.of(args[i]).getFileName();
                Path log = logs.resolve((i == 0 ? "A-" : "B-") + Path.of(args[i]).getFileName() + ".log");
                Process p = new ProcessBuilder(ProcessHandle.current().info().command().orElse("java"), "-jar",
                        args[i], "localhost", String.valueOf(server.getLocalPort()))
                        .redirectErrorStream(true).redirectOutput(log.toFile()).start();
                players[i] = new Player(name, p, server.accept(), log);
            }
            System.out.printf("%d parties, %d ms par coup : %s contre %s%n", games, ms, players[0].name,
                    players[1].name);

            Random random = new Random(2026);
            Board opening = null;
            for (int g = 0; g < games; g++) {
                if (g % 2 == 0)
                    opening = opening(random, g == 0 ? 0 : 2);
                Player red = players[g % 2], black = players[1 - g % 2];
                Board b = new Board(opening.cols, opening.rows, cells(opening));
                int plies = play(b, red, black, ms);
                System.out.printf("Partie %2d : %s en %d demi-coups%n", g + 1, lastResult, plies);
            }
        } finally {
            for (Player p : players)
                if (p != null) {
                    p.socket.close(); // le client lit une fin de connexion et s'arrête de lui-même
                    if (!p.process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS))
                        p.process.destroy();
                }
        }

        System.out.println();
        for (Player p : players)
            System.out.printf("%-28s %2d victoire(s) sur %d (%d en rouge, %d en noir), coup le plus long %d ms, "
                            + "%d dépassement(s) de temps, %d coup(s) refusé(s), profondeur moyenne %s%n", p.name,
                    p.wins, games, p.winsAsRed, p.wins - p.winsAsRed, p.maxMs, p.timeouts, p.invalid, depth(p.log));
        System.out.println("Console des clients : " + logs.toAbsolutePath());
    }

    /** Description de la dernière partie jouée, pour l'affichage. */
    static String lastResult;

    /**
     * Joue une partie complète.
     *
     * @param b     position de départ, rouge au trait ; elle est modifiée pendant la partie
     * @param red   joueur rouge
     * @param black joueur noir
     * @param ms    temps permis par coup, en millisecondes
     * @return le nombre de demi-coups joués
     * @throws IOException si un client se déconnecte ou ne répond plus du tout
     */
    static int play(Board b, Player red, Player black, int ms) throws IOException {
        Player[] side = {red, black};
        for (int s = 0; s < 2; s++)
            side[s].out.println("0 2 " + b.rows + " " + b.cols + " " + ms + " " + s);
        black.out.println("2 " + cells(b));
        String request = "1 " + cells(b);
        for (int ply = 0, mover = GameConnection.RED; ; ply++, mover = 1 - mover) {
            Player p = side[mover], other = side[1 - mover];
            Move m = ask(p, request, b, mover, ms);
            if (m == null) { // dépassement de temps
                p.out.println("5 TIMEOUT");
                other.out.println("5 WIN");
                return end(other, other == red, p.name + " dépasse le temps, " + other.name + " gagne", ply);
            }
            String notation = m.notation(b).replace("-", " - "); // format du serveur : "G1 - E3 - C12"
            b.play(m);
            if (MoveGenerator.moves(b, 1 - mover).isEmpty()) {
                p.out.println("5 WIN " + notation);
                other.out.println("5 LOSS " + notation);
                return end(p, p == red, p.name + " (" + (p == red ? "rouge" : "noir") + ") bat " + other.name,
                        ply + 1);
            }
            request = "3 " + notation;
        }
    }

    /**
     * Enregistre la victoire d'un joueur.
     *
     * @param winner gagnant
     * @param asRed  true si le gagnant jouait les rouges
     * @param text   description du résultat
     * @param plies  nombre de demi-coups joués
     * @return plies
     */
    static int end(Player winner, boolean asRed, String text, int plies) {
        winner.wins++;
        if (asRed)
            winner.winsAsRed++;
        lastResult = text;
        return plies;
    }

    /**
     * Demande un coup à un joueur et attend un coup valide, comme le serveur : message 4 pour un coup invalide.
     *
     * @param p       joueur au trait
     * @param request message de demande (1 avec le plateau pour le premier coup du rouge, 3 avec le dernier coup)
     * @param b       position actuelle
     * @param player  couleur du joueur au trait
     * @param ms      temps permis, en millisecondes
     * @return le coup valide reçu à temps, ou null si le temps est dépassé
     * @throws IOException si le joueur se déconnecte ou ne répond plus du tout
     */
    static Move ask(Player p, String request, Board b, int player, int ms) throws IOException {
        List<Move> legal = MoveGenerator.moves(b, player);
        long sent = System.nanoTime();
        p.out.println(request);
        while (true) {
            p.socket.setSoTimeout(2 * ms + 5000); // attendre un coup en retard pour ne pas le lire à la partie suivante
            String line = p.in.readLine();
            if (line == null)
                throw new IOException(p.name + " s'est déconnecté (voir sa console dans build/arena).");
            long took = (System.nanoTime() - sent) / 1_000_000;
            p.maxMs = Math.max(p.maxMs, took);
            if (took > ms) {
                p.timeouts++;
                return null;
            }
            try {
                Move m = Move.parse(line, b);
                if (legal.contains(m))
                    return m;
            } catch (IllegalArgumentException ignored) {
                // coup illisible : refusé comme un coup illégal
            }
            p.invalid++;
            p.out.println("4");
        }
    }

    /**
     * Ouverture : la position de l'énoncé, suivie de quelques demi-coups au hasard.
     *
     * @param random générateur de hasard
     * @param plies  nombre de demi-coups au hasard, pair pour que le rouge soit au trait
     * @return la position obtenue
     */
    static Board opening(Random random, int plies) {
        // Rangée 12 : pion noir en F12 (indice 5) ; rangée 1 : pion rouge en G1 (indice 138)
        Board b = new Board(12, 12, "0 0 0 0 0 3" + " 0".repeat(132) + " 5 0 0 0 0 0");
        for (int i = 0; i < plies; i++) {
            List<Move> moves = MoveGenerator.moves(b, i % 2);
            b.play(moves.get(random.nextInt(moves.size())));
        }
        return b;
    }

    /**
     * Valeurs des cases d'un plateau, dans le format des messages 1 et 2.
     *
     * @param b plateau
     * @return les valeurs séparées par des espaces, rangée du haut en premier
     */
    static String cells(Board b) {
        StringBuilder out = new StringBuilder();
        for (int c : b.cells)
            out.append(c).append(' ');
        return out.toString().trim();
    }

    /**
     * Profondeur moyenne atteinte par un client, lue dans sa console ("profondeur 5" après chaque coup).
     *
     * @param log console du client
     * @return la moyenne avec une décimale, ou "?" si le client ne l'affiche pas
     * @throws IOException si la console ne peut pas être lue
     */
    static String depth(Path log) throws IOException {
        // ISO-8859-1 : la console du client n'est pas forcément en UTF-8, et seuls les chiffres comptent ici
        Matcher m = Pattern.compile("profondeur (\\d+)").matcher(new String(Files.readAllBytes(log),
                java.nio.charset.StandardCharsets.ISO_8859_1));
        long sum = 0, n = 0;
        while (m.find()) {
            sum += Long.parseLong(m.group(1));
            n++;
        }
        return n == 0 ? "?" : String.format("%.1f", (double) sum / n);
    }
}

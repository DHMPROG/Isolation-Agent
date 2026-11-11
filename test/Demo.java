import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Démonstration en direct : des joueurs se connectent au serveur et jouent des coups valides choisis au hasard parmi
 * ceux de {@link MoveGenerator}, avec une pause entre les coups pour suivre la partie dans la fenêtre du serveur.
 * Chaque coup est aussi affiché dans la console.
 *
 * <p>Deux façons de jouer, à configurer dans le serveur avant de cliquer sur Start :
 * <ul>
 *   <li>{@code java Build.java demo [pause en ms]} : les deux joueurs sur {@code Réseau}, la démo joue les deux
 *       couleurs ;</li>
 *   <li>{@code java Build.java demo [pause en ms] --solo} : un seul joueur sur {@code Réseau}, que la démo joue ;
 *       l'autre est {@code Humain} (on joue à la souris dans le serveur) ou {@code Ordinateur}.</li>
 * </ul>
 * Le serveur peut enchaîner plusieurs parties (mode batch).
 *
 * <p>Chaque joueur est un petit client complet : il lit le plateau reçu, applique le coup adverse et le sien, et
 * enchaîne les parties sans redémarrer. C'est le même déroulement que {@code Client}, avec le hasard à la place de l'IA.
 */
class Demo {

    /**
     * Lance un ou deux joueurs et attend la fin de leurs parties.
     *
     * @param args pause entre les coups, en millisecondes (500 par défaut), et {@code --solo} pour un seul joueur
     * @throws InterruptedException si l'attente des joueurs est interrompue
     */
    public static void main(String[] args) throws InterruptedException {
        List<String> options = List.of(args);
        long pause = options.stream().filter(a -> a.matches("\\d+")).findFirst().map(Long::parseLong).orElse(500L);
        int count = options.contains("--solo") ? 1 : 2;

        List<Thread> players = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Thread player = new Thread(() -> play(pause));
            player.start();
            players.add(player);
            Thread.sleep(300); // le premier connecté joue les rouges quand les deux joueurs sont sur Réseau
        }
        for (Thread player : players)
            player.join();
    }

    /**
     * Un joueur : se connecte au serveur local et joue au hasard jusqu'à la fermeture de la connexion.
     *
     * @param pause pause avant chaque coup, en millisecondes ; elle est limitée à la moitié du temps par coup
     */
    static void play(long pause) {
        Random random = new Random();
        try (GameConnection connection = new GameConnection("localhost", 8888)) {
            GameConnection.GameInfo game = null;
            Board board = null;
            for (GameConnection.Message message; (message = connection.readMessage()) != null; ) {
                switch (message.getCommand()) {
                    case GameConnection.GAME_INFO -> {
                        game = connection.parseGameInfo(message);
                        System.out.println("Nouvelle partie : la démo joue les " + color(game) + "s.");
                    }
                    case GameConnection.PLAY_RED, GameConnection.PLAY_BLACK -> {
                        board = new Board(game.getCols(), game.getRows(), message.getData());
                        if (message.getCommand() == GameConnection.PLAY_RED) // le rouge joue dès le plateau reçu
                            playRandom(connection, board, game, random, pause);
                    }
                    case GameConnection.PLAY -> {
                        Move last = Move.parse(message.getData(), board);
                        if (last != null)
                            board.play(last);
                        playRandom(connection, board, game, random, pause);
                    }
                    case GameConnection.INVALID_MOVE -> {
                        System.out.println(color(game) + " : coup refusé par le serveur, arrêt.");
                        return;
                    }
                    case GameConnection.GAME_OVER -> System.out.println(color(game) + " : fin de partie, " + message.getData());
                    default -> System.out.println(color(game) + " : message inconnu " + message.getCommand());
                }
            }
        } catch (IOException e) {
            System.out.println("Connexion au serveur impossible (" + e.getMessage() + "). Dans le serveur, mettre les "
                    + "deux joueurs sur Réseau (ou un seul avec --solo) et cliquer sur Start avant de lancer la démo.");
        }
    }

    /**
     * Choisit un coup valide au hasard, attend, l'envoie au serveur et l'applique au plateau.
     *
     * @param connection connexion au serveur
     * @param board      plateau de la partie en cours
     * @param game       informations de la partie (couleur, temps par coup)
     * @param random     générateur de hasard
     * @param pause      pause voulue avant le coup, en millisecondes
     * @throws IOException si le coup ne peut pas être envoyé
     */
    static void playRandom(GameConnection connection, Board board, GameConnection.GameInfo game, Random random,
                           long pause) throws IOException {
        List<Move> moves = MoveGenerator.moves(board, game.getSide());
        if (moves.isEmpty())
            return; // bloqué : le serveur va annoncer la fin de la partie
        Move move = moves.get(random.nextInt(moves.size()));
        try {
            // Rester bien sous le temps permis (0 ou moins : pas de limite connue)
            Thread.sleep(game.getMaxMoveTime() > 0 ? Math.min(pause, game.getMaxMoveTime() / 2) : pause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.printf("%-5s %-12s (%d coups possibles, %d cases détruites)%n", color(game), move.notation(board),
                moves.size(), board.destroyed);
        connection.sendMove(move.notation(board));
        board.play(move);
    }

    /**
     * Nom de la couleur jouée, pour l'affichage.
     *
     * @param game informations de la partie, ou null avant le premier message
     * @return "rouge", "noir" ou "?"
     */
    static String color(GameConnection.GameInfo game) {
        return game == null ? "?" : game.getSide() == GameConnection.RED ? "rouge" : "noir";
    }
}

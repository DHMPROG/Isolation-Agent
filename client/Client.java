import java.io.*;

/**
 * Point d'entrée du programme ({@code java -jar Client-eq307.jar [hote] [port]}) : se connecte au serveur de jeu
 * avec {@link GameConnection} et traite ses messages (voir la section Protocole de communication du README).
 *
 * <p>Le plateau reçu en début de partie est lu dans un {@link Board}, qui suit ensuite la partie : chaque coup adverse
 * reçu et chaque coup joué y sont appliqués. Nos coups sont choisis par {@link AlphaBeta#bestMove}.
 */
class Client {

    // shortcut: profondeur fixe, sans regarder le temps permis (142 ms au plus contre le niveau 1, mais plusieurs
    //  secondes en profondeur 4) ; à remplacer par l'approfondissement itératif borné par ce temps (CP2-01, CP2-02)
    /** Profondeur de recherche, en demi-coups. */
    static final int DEPTH = 3;

    /**
     * Se connecte au serveur et traite ses messages jusqu'à la fermeture de la connexion.
     *
     * @param args hôte (par défaut {@code localhost}) puis port (par défaut 8888), tous deux facultatifs
     */
    public static void main(String[] args) {
        String host = args.length >= 1 ? args[0] : "localhost";
        int port = args.length >= 2 ? Integer.parseInt(args[1]) : 8888;
        Board board = null; // plateau de la partie en cours

        try (GameConnection connection = new GameConnection(host, port)) {

            GameConnection.GameInfo game = null;

            System.out.println("Connecté à " + host + ":" + port);

            while (true) {
                GameConnection.Message message = connection.readMessage();

                if (message == null) {
                    System.out.println("Connexion fermée.");
                    break;
                }

                switch (message.getCommand()) {

                    case GameConnection.GAME_INFO:
                        game = connection.parseGameInfo(message);
                        System.out.println(
                            "Nouvelle partie :"
                            + "\n  Plateau : " + game.getRows() + " x " + game.getCols()
                            + "\n  Temps maximal par coup : "
                            + game.getMaxMoveTime() + " ms");
                        break;

                    case GameConnection.PLAY_RED:
                        // Le serveur n'envoie pas de message 3 avant le premier coup : le rouge joue dès maintenant
                        board = new Board(game.getCols(), game.getRows(), message.getData());
                        System.out.println("Nouvelle partie! Vous jouez rouge.");
                        playBest(connection, board, game.getSide());
                        break;

                    case GameConnection.PLAY_BLACK:
                        board = new Board(game.getCols(), game.getRows(), message.getData());
                        System.out.println("Nouvelle partie! Vous jouez noir.");
                        System.out.println("Attendez le coup des rouges.");
                        break;

                    case GameConnection.PLAY:
                        // TODO CP2-03 : vérifier que le coup adverse est valide avant de l'appliquer
                        System.out.println("Dernier coup : " + message.getData());
                        Move last = Move.parse(message.getData(), board);
                        if (last != null) // null : coup factice A8-A8 d'une ancienne version du serveur
                            board.play(last);
                        playBest(connection, board, game.getSide());
                        break;

                    case GameConnection.INVALID_MOVE:
                        // TODO CP2-04 : annuler notre coup sur le plateau et en proposer un autre
                        System.out.println("Coup refusé par le serveur.");
                        break;

                    case GameConnection.GAME_OVER:
                        if (message.getData().isEmpty()) {
                            System.out.println("Partie terminée.");
                        }
                        else {
                            System.out.println("Partie terminée. Dernier coup : "+ message.getData());
                        }
                        break;

                    default:
                        System.out.println(
                                "Commande inconnue : "
                                + message.getCommand());
                        break;
                }
            }

        } catch (IOException | IllegalArgumentException e) {
            // TODO CP2-05 : un message invalide ne doit pas arrêter le client pour toutes les parties suivantes
            System.out.println("Erreur réseau : " + e.getMessage());
        }
    }

    /**
     * Choisit notre coup avec l'IA, l'envoie au serveur, l'applique au plateau, puis affiche le plateau obtenu.
     *
     * @param connection connexion au serveur
     * @param board      plateau de la partie en cours, à jour avec le dernier coup adverse
     * @param side       notre couleur ({@code GameConnection.RED} ou {@code GameConnection.BLACK})
     * @throws IOException si le coup ne peut pas être envoyé
     */
    static void playBest(GameConnection connection, Board board, int side) throws IOException {
        long start = System.nanoTime();
        Move move = AlphaBeta.bestMove(board, side, DEPTH);
        if (move == null) {
            System.out.println("Aucun coup possible : le serveur va annoncer la fin de la partie.");
            return;
        }
        connection.sendMove(move.notation(board));
        System.out.println("Notre coup : " + move.notation(board) + " (" + (System.nanoTime() - start) / 1_000_000
                + " ms, " + AlphaBeta.nodes + " noeuds)");
        board.play(move);
        System.out.println(board);
    }
}

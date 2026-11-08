import java.io.*;

/**
 * Point d'entrée du programme ({@code java -jar Client-eq307.jar [hote] [port]}) : se connecte au serveur de jeu
 * avec {@link GameConnection} et traite ses messages (voir la section Protocole de communication du README).
 *
 * <p>Version actuelle : client de base fourni par le cours, où les coups sont saisis à la console. Le plateau reçu
 * en début de partie est déjà lu dans un {@link Board} ; l'IA sera branchée ici avec la tâche CP1-11.
 */
class Client {

    /**
     * Se connecte au serveur et traite ses messages jusqu'à la fermeture de la connexion.
     *
     * @param args hôte (par défaut {@code localhost}) puis port (par défaut 8888), tous deux facultatifs
     */
    public static void main(String[] args) {
        String host = args.length >= 1 ? args[0] : "localhost";
        int port = args.length >= 2 ? Integer.parseInt(args[1]) : 8888;
        // Plateau de la partie en cours, utilisé par l'IA à partir de CP1-11
        Board board = null;

        
        try (GameConnection connection = new GameConnection(host, port);
             BufferedReader console =new BufferedReader(new InputStreamReader(System.in))
            ) {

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

                        System.out.println(
                                "Nouvelle partie! Vous jouez rouge.");

                        System.out.println(
                                "Entrez votre premier coup : ");

                        connection.sendMove(console.readLine());                       
                        break;

                    case GameConnection.PLAY_BLACK:
                        board = new Board(game.getCols(), game.getRows(), message.getData());

                        System.out.println("Nouvelle partie! Vous jouez noir.");

                        System.out.println("Attendez le coup des rouges.");

                        break;

                    case GameConnection.PLAY:
                        // TODO CP1-11 : appliquer le coup reçu (Move.parse puis board.play), puis répondre avec
                        //  AlphaBeta.bestMove au lieu de lire la console, sans oublier d'appliquer notre propre coup
                        System.out.println("Dernier coup : "+ message.getData());

                        System.out.println("Entrez votre coup : ");

                        connection.sendMove(console.readLine());

                        break;

                    case GameConnection.INVALID_MOVE:
                        System.out.println("Coup invalide, entrez un nouveau coup : ");

                        connection.sendMove(console.readLine());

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
}

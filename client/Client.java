import java.io.*;
import java.util.*;

/**
 * Point d'entrée du programme ({@code java -jar Client-eq307.jar [hote] [port]}) : se connecte au serveur de jeu
 * avec {@link GameConnection} et traite ses messages (voir la section Protocole de communication du README).
 *
 * <p>Le plateau reçu en début de partie est lu dans un {@link Board}, qui suit ensuite la partie : chaque coup adverse
 * reçu et chaque coup joué y sont appliqués. Nos coups sont choisis par {@link AlphaBeta#bestMoveUntil}, dans le temps
 * permis par le serveur.
 *
 * <p>Labo Isolation - GR03 - Équipe 307
 *
 * @author Amine Dahmane
 * @author Eliott Demers-Gagné
 * @author Mattias Gasparello
 */
class Client {

    static Move lastMove;
    static List<Move> refused = new ArrayList<>();

    /**
     * Temps de recherche permis pour un coup (CP2-01) : le temps maximal reçu dans le message 0, moins une réserve
     * pour l'envoi du coup, le ramasse-miettes et l'écart entre notre horloge et celle du serveur. La réserve est de
     * 10 % du temps permis, et d'au moins 150 ms.
     *
     * @param maxMoveTime temps maximal par coup reçu du serveur, en millisecondes
     * @return le temps de recherche, en nanosecondes, au moins 20 ms
     */
    static long searchTime(int maxMoveTime) {
        return Math.max(20, maxMoveTime - Math.max(150, maxMoveTime / 10)) * 1_000_000L;
    }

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
                long received = System.nanoTime(); // le temps permis pour notre coup court dès la demande du serveur

                if (message == null) {
                    System.out.println("Connexion fermée.");
                    break;
                }

                // Un message illisible ou inattendu fait au pire perdre la partie en cours, jamais les suivantes
                try {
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
                            playBest(connection, board, game, received);
                            break;

                        case GameConnection.PLAY_BLACK:
                            board = new Board(game.getCols(), game.getRows(), message.getData());
                            System.out.println("Nouvelle partie! Vous jouez noir.");
                            System.out.println("Attendez le coup des rouges.");
                            break;

                        case GameConnection.PLAY:
                            System.out.println("Dernier coup : " + message.getData());
                            if(board == null){
                                System.out.println("Plateau non initialisé, impossible de jouer le coup.");
                                break;
                            }
                            boolean valid = playOpponentMove(board, message.getData(), 1 - game.getSide());
                            if (!valid){
                                System.out.println("Coup adverse invalide selon nos règles : " + message.getData());
                                System.out.println("Arrêt de la partie en cours, le plateau est réinitialisé.");
                                board = null;
                                break;
                            }
                            // if (!playOpponentMove(board, message.getData(), 1 - game.getSide()))
                            //     System.out.println("Coup adverse invalide selon nos règles : " + message.getData());
                            playBest(connection, board, game, received);
                            break;

                        case GameConnection.INVALID_MOVE:
                            System.out.println("Coup refusé par le serveur : " + lastMove.notation(board));
                            board.undo(lastMove);
                            refused.add(lastMove);
                            List<Move> moves = MoveGenerator.moves(board, game.getSide());
                            moves.removeAll(refused);
                            if (moves.isEmpty()) {
                                System.out.println("Aucun autre coup possible.");
                                break;
                            }
                            lastMove = moves.get(0);
                            connection.sendMove(lastMove.notation(board));
                            System.out.println("Nouveau coup : " + lastMove.notation(board));
                            board.play(lastMove);
                            break;

                        case GameConnection.GAME_OVER:
                            System.out.println("Partie terminée : " + message.getData());
                            lastMove = null;
                            refused.clear();
                            break;

                        default:
                            System.out.println(
                                    "Commande inconnue : "
                                    + message.getCommand());
                            break;
                    }
                } catch (IOException | RuntimeException e) {
                    System.out.println("Message ignoré (" + e + ") : " + message.getCommand() + " "
                            + message.getData());
                }
            }

        } catch (IOException e) {
            System.out.println("Erreur réseau : " + e.getMessage());
        }
    }

    /**
     * Vérifie le coup adverse reçu dans le message 3, puis l'applique au plateau (CP2-03). Le serveur est l'arbitre :
     * un coup qu'il a accepté mais que nos règles refusent est quand même appliqué s'il déplace bien le pion adverse,
     * pour que notre plateau reste celui du serveur. Sinon, il n'est pas applicable et le plateau ne change pas.
     *
     * @param board    plateau de la partie en cours
     * @param data     coup reçu, par exemple "G1 - E3 - C12"
     * @param opponent couleur de l'adversaire
     * @return true si le coup fait partie des coups valides de l'adversaire, ou si c'est le coup factice A8-A8
     * @throws IllegalArgumentException si le coup est illisible ou sort du plateau
     */
    static boolean playOpponentMove(Board board, String data, int opponent) {
        Move m = Move.parse(data, board);
        if (m == null) // coup factice A8-A8 d'une ancienne version du serveur : rien à jouer
            return true;
        boolean valid = MoveGenerator.moves(board, opponent).contains(m);
        
        // if (valid || m.from() == board.pawn[opponent])
        //     board.play(m);
        // return valid;
        if(!valid)
            return false;
        board.play(m);
        return true;
    }

    /**
     * Choisit notre coup avec l'IA, l'envoie au serveur, l'applique au plateau, puis affiche le plateau obtenu.
     *
     * @param connection connexion au serveur
     * @param board      plateau de la partie en cours, à jour avec le dernier coup adverse
     * @param game       informations de la partie : notre couleur et le temps maximal par coup
     * @param received   moment où la demande de coup a été reçue, selon {@link System#nanoTime()}
     * @throws IOException si le coup ne peut pas être envoyé
     */
    static void playBest(GameConnection connection, Board board, GameConnection.GameInfo game, long received)
            throws IOException {
        refused.clear();
        Move move = AlphaBeta.bestMoveUntil(board, game.getSide(), received + searchTime(game.getMaxMoveTime()));
        if (move == null) {
            System.out.println("Aucun coup possible : le serveur va annoncer la fin de la partie.");
            return;
        }
        connection.sendMove(move.notation(board));
        System.out.println("Notre coup : " + move.notation(board) + " (" + (System.nanoTime() - received) / 1_000_000
                + " ms, profondeur " + AlphaBeta.depthReached + ", " + AlphaBeta.nodes + " noeuds)");
        board.play(move);
        lastMove = move;
        System.out.println(board);
    }
}

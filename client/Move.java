import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Un coup : case de départ, case d'arrivée et case détruite, chacune désignée par son indice dans
 * {@link Board#cells}.
 *
 * <p>Un {@code record} suffit : le coup est immuable, et {@code equals} et {@code hashCode} sont générés, ce qui
 * permet de comparer des coups ou de les ranger dans un ensemble. Les méthodes statiques font la conversion avec la
 * notation du serveur : colonnes A, B, ... de gauche à droite, rangées 1, 2, ... de bas en haut, par exemple
 * "G1-E3-C12".
 *
 * <p>Labo Isolation - GR03 - Équipe 307
 *
 * @param from    case de départ du pion
 * @param to      case d'arrivée du pion
 * @param destroy case détruite après le déplacement
 * @author Amine Dahmane
 * @author Eliott Demers-Gagné
 * @author Mattias Gasparello
 */
record Move(int from, int to, int destroy) {

    /** Trois cases (lettre puis rangée à 1 ou 2 chiffres), avec ou sans tiret, une fois les espaces retirés. */
    private static final Pattern FORMAT = Pattern.compile("([A-Z]\\d{1,2})-?([A-Z]\\d{1,2})-?([A-Z]\\d{1,2})");

    /**
     * Lit un coup écrit en notation. Le coup n'est pas vérifié selon les règles du jeu.
     *
     * @param text coup sous la forme "G1-E3-C12", "G1E3C12" ou "G1 - E3 - C12" (format envoyé par le serveur),
     *             en majuscules ou en minuscules
     * @param b    plateau, pour ses dimensions
     * @return le coup lu, ou {@code null} pour le coup factice "A8-A8" que l'énoncé annonce avant le premier coup
     *         des rouges
     * @throws IllegalArgumentException si le texte n'est pas un coup de trois cases ou si une case est hors du
     *                                  plateau
     */
    static Move parse(String text, Board b) {
        String s = text.replaceAll("\\s", "").toUpperCase();
        if (s.equals("A8-A8") || s.equals("A8A8"))
            return null;
        Matcher m = FORMAT.matcher(s);
        if (!m.matches())
            throw new IllegalArgumentException("Coup illisible : " + text);
        return new Move(square(m.group(1), b), square(m.group(2), b), square(m.group(3), b));
    }

    /**
     * Écrit le coup dans la notation attendue par le serveur.
     *
     * @param b plateau, pour ses dimensions
     * @return le coup, par exemple "G1-E3-C12"
     */
    String notation(Board b) {
        return name(from, b) + "-" + name(to, b) + "-" + name(destroy, b);
    }

    /**
     * Convertit le nom d'une case en indice.
     *
     * @param name nom de la case, colonne puis rangée, par exemple "G1"
     * @param b    plateau, pour ses dimensions
     * @return l'indice de la case dans {@link Board#cells}
     * @throws IllegalArgumentException si la case est hors du plateau ou si la rangée n'est pas un nombre
     */
    static int square(String name, Board b) {
        int x = Character.toUpperCase(name.charAt(0)) - 'A';
        int row = Integer.parseInt(name.substring(1));
        if (x < 0 || x >= b.cols || row < 1 || row > b.rows)
            throw new IllegalArgumentException("Case hors du plateau : " + name);
        // La rangée 1 est en bas du plateau, donc sur la dernière ligne du tableau
        return (b.rows - row) * b.cols + x;
    }

    /**
     * Convertit un indice de case en nom.
     *
     * @param square indice de la case dans {@link Board#cells}
     * @param b      plateau, pour ses dimensions
     * @return le nom de la case, par exemple "G1"
     */
    static String name(int square, Board b) {
        return (char) ('A' + square % b.cols) + String.valueOf(b.rows - square / b.cols);
    }
}

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Un coup : case de départ, case d'arrivée et case détruite, désignées par leur indice dans Board.cells. */
record Move(int from, int to, int destroy) {

    // "G1-E3-C12" ou "G1E3C12", espaces retirés ; la troisième case est absente dans le coup factice "A8-A8"
    private static final Pattern FORMAT =
            Pattern.compile("([A-Z]\\d{1,2})-?([A-Z]\\d{1,2})(?:-?([A-Z]\\d{1,2}))?");

    /** Lit un coup, y compris "G1 - E3 - C12" envoyé par le serveur. Retourne null pour le coup factice "A8-A8". */
    static Move parse(String text, Board b) {
        Matcher m = FORMAT.matcher(text.replaceAll("\\s", "").toUpperCase());
        if (!m.matches())
            throw new IllegalArgumentException("Coup illisible : " + text);
        if (m.group(3) == null)
            return null;
        return new Move(square(m.group(1), b), square(m.group(2), b), square(m.group(3), b));
    }

    /** Notation attendue par le serveur, par exemple "G1-E3-C12". */
    String notation(Board b) {
        return name(from, b) + "-" + name(to, b) + "-" + name(destroy, b);
    }

    /** "G1" vers l'indice de la case. */
    static int square(String name, Board b) {
        int x = Character.toUpperCase(name.charAt(0)) - 'A';
        int row = Integer.parseInt(name.substring(1));
        if (x < 0 || x >= b.cols || row < 1 || row > b.rows)
            throw new IllegalArgumentException("Case hors du plateau : " + name);
        return (b.rows - row) * b.cols + x;
    }

    /** Indice de la case vers "G1". */
    static String name(int square, Board b) {
        return (char) ('A' + square % b.cols) + String.valueOf(b.rows - square / b.cols);
    }
}

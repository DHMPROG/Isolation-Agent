/** Un coup : case de départ, case d'arrivée et case détruite, désignées par leur indice dans Board.cells. */
record Move(int from, int to, int destroy) {

    static Move parse(String text, Board b) {
        throw new UnsupportedOperationException("À implémenter (CP1-02)");
    }

    String notation(Board b) {
        throw new UnsupportedOperationException("À implémenter (CP1-02)");
    }

    static int square(String name, Board b) {
        throw new UnsupportedOperationException("À implémenter (CP1-02)");
    }

    static String name(int square, Board b) {
        throw new UnsupportedOperationException("À implémenter (CP1-02)");
    }
}

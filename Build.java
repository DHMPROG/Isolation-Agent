import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * Commandes du projet, l'équivalent des scripts d'un package.json, sans outil à installer : le JDK suffit.
 * À lancer depuis la racine du dépôt :
 * <pre>
 * java Build.java test               compile et lance les tests
 * java Build.java test --debug       idem, avec le détail de chaque vérification
 * java Build.java test --plateaux    idem, et écrit les positions testées pour les ouvrir dans le serveur
 * java Build.java jar                génère Client-eq307.jar
 * java Build.java run [hote] [port]  génère Client-eq307.jar puis lance le client
 * java Build.java demo [pause en ms]  deux joueurs au hasard contre le serveur, pour suivre les coups en direct
 * java Build.java demo --solo         un seul joueur, contre un humain ou l'ordinateur du serveur
 * java Build.java arena A.jar B.jar [parties] [ms]  deux versions du client l'une contre l'autre, sans le serveur
 * </pre>
 *
 * <p>javac et jar sont appelés par l'API {@link ToolProvider} du JDK : la commande jar n'a donc pas besoin d'être
 * dans le PATH, ce qui n'est souvent pas le cas sous Windows.
 */
public class Build {

    /** Nom imposé par l'énoncé pour le fichier remis. */
    static final String JAR = "Client-eq307.jar";

    /**
     * Exécute la commande demandée et termine avec son code de sortie.
     *
     * @param args la commande (test, jar, run, demo ou arena), suivie des arguments transmis aux tests (--debug,
     *             --plateaux), au client (hôte et port), à la démo (pause entre les coups, --solo) ou à l'arbitre
     *             (les deux .jar, le nombre de parties et le temps par coup)
     * @throws Exception si un fichier ne peut pas être lu ou écrit, ou si le processus lancé est interrompu
     */
    public static void main(String[] args) throws Exception {
        String task = args.length > 0 ? args[0] : "";
        switch (task) {
            case "test", "demo", "arena" -> {
                // Outils de test compilés à part, dans build/, pour ne pas se retrouver dans le .jar
                compile("build", "client", "test");
                String main = switch (task) {
                    case "test" -> "Tests";
                    case "demo" -> "Demo";
                    default -> "Arena";
                };
                System.exit(java(List.of("-cp", "build", main), args));
            }
            case "jar" -> jar();
            case "run" -> {
                jar();
                System.exit(java(List.of("-jar", JAR), args));
            }
            default -> {
                System.out.println("Usage : java Build.java test [--debug] [--plateaux] | jar | run [hote] [port]"
                        + " | demo [pause en ms] [--solo] | arena A.jar B.jar [parties] [ms par coup]");
                System.exit(task.isEmpty() ? 0 : 1);
            }
        }
    }

    /**
     * Compile client/ dans out/, puis crée le .jar à la racine du dépôt.
     *
     * @throws IOException si out/ ne peut pas être vidé ou si client/ ne peut pas être lu
     */
    static void jar() throws IOException {
        compile("out", "client");
        tool("jar", "--create", "--file", JAR, "--main-class", "Client", "-C", "out", ".");
        System.out.println(JAR + " généré.");
    }

    /**
     * Compile tous les fichiers .java des dossiers donnés. Le dossier de sortie est vidé d'abord, pour qu'une classe
     * supprimée des sources ne reste pas dans le .jar.
     *
     * @param outDir     dossier des fichiers .class
     * @param sourceDirs dossiers des fichiers .java
     * @throws IOException si un dossier ne peut pas être lu ou vidé
     */
    static void compile(String outDir, String... sourceDirs) throws IOException {
        Path out = Path.of(outDir);
        if (Files.exists(out)) {
            try (Stream<Path> files = Files.walk(out)) {
                files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); // fichiers avant dossiers
            }
        }
        // --release 17 : le .jar doit aussi tourner sur une machine du laboratoire équipée de Java 17
        List<String> args = new ArrayList<>(List.of("-encoding", "UTF-8", "--release", "17", "-d", outDir));
        for (String dir : sourceDirs) {
            try (Stream<Path> files = Files.list(Path.of(dir))) {
                files.filter(p -> p.toString().endsWith(".java")).forEach(p -> args.add(p.toString()));
            }
        }
        tool("javac", args.toArray(new String[0]));
    }

    /**
     * Lance un outil du JDK et arrête le script avec son code de sortie s'il échoue.
     *
     * @param name nom de l'outil, par exemple javac ou jar
     * @param args arguments de l'outil
     * @throws IllegalStateException si l'outil est introuvable (Java lancé depuis un JRE au lieu d'un JDK)
     */
    static void tool(String name, String... args) {
        ToolProvider tool = ToolProvider.findFirst(name)
                .orElseThrow(() -> new IllegalStateException(name + " introuvable : il faut un JDK, pas un JRE."));
        int code = tool.run(System.out, System.err, args);
        if (code != 0)
            System.exit(code);
    }

    /**
     * Lance un programme Java avec le même exécutable java que ce script, en partageant la console.
     *
     * @param args       arguments de la commande java
     * @param scriptArgs arguments de ce script : tous sauf le premier (le nom de la commande) sont ajoutés à la fin
     * @return le code de sortie du programme
     * @throws IOException          si le programme ne peut pas être lancé
     * @throws InterruptedException si l'attente du programme est interrompue
     */
    static int java(List<String> args, String[] scriptArgs) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        command.add(ProcessHandle.current().info().command().orElse("java"));
        command.addAll(args);
        command.addAll(List.of(scriptArgs).subList(1, scriptArgs.length));
        return new ProcessBuilder(command).inheritIO().start().waitFor();
    }
}

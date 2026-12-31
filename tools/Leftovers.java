import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Finds methods and fields that nothing uses: names that are written once in the whole game, where they are declared.
 * It only looks at the text, so it can miss one that shares its name with something else, but what it finds is real.
 * Constants in capitals are left alone, because a list of them may well be longer than what is used so far.
 */
public class Leftovers {
    // Comments, text and characters. They come first, so a name in a sentence doesn't count.
    private static final Pattern NOT_CODE = Pattern.compile(
            "\"\"\".*?\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])+'|//[^\\n]*|/\\*.*?\\*/",
            Pattern.DOTALL);
    private static final Pattern NAME = Pattern.compile("[A-Za-z_]\\w*");
    // A type and a name after some spaces, then the ( of a method or the = , ; of a field. Not one that is @Override.
    private static final Pattern DECLARED = Pattern.compile("(?m)(@Override\\s+)?^ {4,12}"
            + "((?:public |protected |private |static |final |abstract |volatile |synchronized )*)"
            + "(\\w[\\w.<>\\[\\], ?]*?) ([A-Za-z_]\\w*)(\\(|;| =|,)");

    public static void main(String[] a) throws IOException {
        Map<Path, String> game = read(Path.of("app/src/main/java")), all = new HashMap<>(game);
        all.putAll(read(Path.of("tools")));
        all.putAll(read(Path.of("app/src/test/java")));
        Map<String, Integer> times = new HashMap<>();
        for (String text : all.values()) {
            Matcher m = NAME.matcher(text);
            while (m.find()) {
                times.merge(m.group(), 1, Integer::sum);
            }
        }
        TreeSet<String> found = new TreeSet<>();
        game.forEach((file, text) -> {
            Matcher m = DECLARED.matcher(text);
            while (m.find()) {
                String name = m.group(4), type = m.group(3);
                boolean statement = List.of("return", "new", "throw", "else", "case", "package", "import")
                        .contains(type);
                boolean constant = name.equals(name.toUpperCase(java.util.Locale.ROOT)) && name.length() > 1;
                if (m.group(1) == null && !statement && !constant && times.get(name) == 1) {
                    found.add(file.getFileName() + ": " + name);
                }
            }
        });
        found.forEach(System.out::println);
        System.out.println(found.isEmpty() ? "ALL PASS" : found.size() + " UNUSED");
        System.exit(found.isEmpty() ? 0 : 1);
    }

    private static Map<Path, String> read(Path root) throws IOException {
        Map<Path, String> out = new HashMap<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                out.put(p, NOT_CODE.matcher(Files.readString(p)).replaceAll(" "));
            }
        }
        return out;
    }
}

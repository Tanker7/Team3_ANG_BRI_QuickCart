import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Matches PIT mutants between two mutations.xml files (generated with fullMutationMatrix=true)
 * by class, method, method descriptor, line, mutator and instruction indexes, and reports
 * status changes and which mutants the AI test class kills.
 *
 * Usage: java CompareMutants.java before/mutations.xml after/mutations.xml [aiTestClassFragment]
 */
public class CompareMutants {

    record Mutant(String key, String cls, String method, int line, String mutator, String description,
                  String status, List<String> killers) {}

    public static void main(String[] args) throws Exception {
        String aiFragment = args.length > 2 ? args[2] : "CouponPricingAiTest";
        Map<String, Mutant> before = read(Path.of(args[0]));
        Map<String, Mutant> after = read(Path.of(args[1]));

        System.out.println("BEFORE: " + args[0]);
        summarize(before, aiFragment);
        System.out.println("AFTER:  " + args[1]);
        summarize(after, aiFragment);

        Set<String> keys = new TreeSet<>(before.keySet());
        keys.addAll(after.keySet());
        int onlyBefore = 0, onlyAfter = 0, changed = 0, newlyKilled = 0, aiOnly = 0;
        System.out.println();
        System.out.println("class,method,line,mutator,before_status,after_status,before_killers,after_killers,after_ai_killers,description");
        for (String key : keys) {
            Mutant b = before.get(key), a = after.get(key);
            if (b == null) { onlyAfter++; System.out.println("ONLY-IN-AFTER," + key); continue; }
            if (a == null) { onlyBefore++; System.out.println("ONLY-IN-BEFORE," + key); continue; }
            long aiKillers = a.killers().stream().filter(t -> t.contains(aiFragment)).count();
            if (!b.status().equals(a.status())) changed++;
            if (!b.status().equals("KILLED") && a.status().equals("KILLED")) newlyKilled++;
            if (aiKillers > 0 && aiKillers == a.killers().size()) aiOnly++;
            System.out.printf("%s,%s,%d,%s,%s,%s,%d,%d,%d,\"%s\"%n", a.cls(), a.method(), a.line(), a.mutator(),
                    b.status(), a.status(), b.killers().size(), a.killers().size(), aiKillers, a.description());
        }
        System.out.println();
        System.out.println("Matched mutants: " + (keys.size() - onlyBefore - onlyAfter) + " of " + keys.size()
                + " (only in before: " + onlyBefore + ", only in after: " + onlyAfter + ")");
        System.out.println("Status changes: " + changed);
        System.out.println("Not killed before, killed after: " + newlyKilled);
        System.out.println("Killed after only by " + aiFragment + " tests: " + aiOnly);

        System.out.println();
        System.out.println("Mutants killed by " + aiFragment + " in AFTER (with all killing AI tests):");
        for (Mutant a : after.values()) {
            List<String> ai = a.killers().stream().filter(t -> t.contains(aiFragment)).map(CompareMutants::shortName).toList();
            if (!ai.isEmpty()) System.out.printf("  %s.%s line %d %s: %s%n", a.cls(), a.method(), a.line(), a.mutator(), ai);
        }
        System.out.println();
        System.out.println("Surviving / not killed in AFTER:");
        for (Mutant a : after.values())
            if (!a.status().equals("KILLED")) System.out.printf("  %s %s.%s line %d %s: %s%n", a.status(), a.cls(), a.method(), a.line(), a.mutator(), a.description());
    }

    private static void summarize(Map<String, Mutant> mutants, String aiFragment) {
        Map<String, Integer> byStatus = new TreeMap<>();
        Set<String> tests = new TreeSet<>();
        for (Mutant m : mutants.values()) {
            byStatus.merge(m.status(), 1, Integer::sum);
            tests.addAll(m.killers());
        }
        long aiTests = tests.stream().filter(t -> t.contains(aiFragment)).count();
        System.out.println("  total=" + mutants.size() + " " + byStatus + "; distinct killing tests=" + tests.size()
                + " (of which " + aiFragment + ": " + aiTests + ")");
    }

    private static Map<String, Mutant> read(Path file) throws Exception {
        var doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(file.toString()));
        NodeList nodes = doc.getElementsByTagName("mutation");
        Map<String, Mutant> result = new LinkedHashMap<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            Element e = (Element) nodes.item(i);
            String cls = text(e, "mutatedClass").replace("edu.testing.quickcart.", "");
            String method = text(e, "mutatedMethod");
            String desc = text(e, "methodDescription");
            int line = Integer.parseInt(text(e, "lineNumber"));
            String mutator = text(e, "mutator").replaceAll(".*\\.", "");
            List<String> indexes = new ArrayList<>();
            NodeList idx = e.getElementsByTagName("index");
            for (int j = 0; j < idx.getLength(); j++) indexes.add(idx.item(j).getTextContent());
            String key = String.join(",", cls, method + desc.replace(',', ' '), String.valueOf(line), mutator, String.join(" ", indexes));
            String killing = text(e, "killingTests");
            List<String> killers = killing.isEmpty() ? List.of() : List.of(killing.split("\\|"));
            if (result.put(key, new Mutant(key, cls, method, line, mutator, text(e, "description"),
                    e.getAttribute("status"), killers)) != null)
                throw new IllegalStateException("duplicate mutant key " + key);
        }
        return result;
    }

    private static String text(Element e, String tag) {
        NodeList n = e.getElementsByTagName(tag);
        return n.getLength() == 0 ? "" : n.item(0).getTextContent();
    }

    private static String shortName(String testId) {
        return testId.replaceAll(".*\\[(method|test-template|property):([^(\\]]*).*", "$2");
    }
}

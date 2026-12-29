import java.util.*;

public class Optimizer {
    static boolean isNum(String s)  { return s != null && s.matches("-?\\d+"); }
    static boolean isTemp(String s) { return s != null && s.matches("t\\d+"); }

    static Integer fold(String op, int x, int y) {
        switch (op) {
            case "+":  return x + y;
            case "-":  return x - y;
            case "*":  return x * y;
            case "/":  return y == 0 ? null : x / y;
            case "<":  return x < y ? 1 : 0;
            case ">":  return x > y ? 1 : 0;
            case "<=": return x <= y ? 1 : 0;
            case ">=": return x >= y ? 1 : 0;
            case "==": return x == y ? 1 : 0;
        }
        return null;
    }

    static List<TAC> optimize(List<TAC> code) {
        Map<String, String> consts = new HashMap<>();
        List<TAC> out = new ArrayList<>();

        for (TAC t : code) {
            String a = consts.getOrDefault(t.a, t.a);   // constant propagation
            String b = consts.getOrDefault(t.b, t.b);
            String op = t.op;

            if (isNum(a) && isNum(b)) {                 // constant folding
                Integer r = fold(op, Integer.parseInt(a), Integer.parseInt(b));
                if (r != null) { op = "="; a = String.valueOf(r); b = null; }
            }
            if (op.equals("=") && isTemp(t.res) && isNum(a)) consts.put(t.res, a);
            out.add(new TAC(op, a, b, t.res));
        }

        // dead temp removal
        Set<String> used = new HashSet<>();
        for (TAC t : out) { if (isTemp(t.a)) used.add(t.a); if (isTemp(t.b)) used.add(t.b); }
        out.removeIf(t -> t.op.equals("=") && isTemp(t.res) && !used.contains(t.res));
        return out;
    }
}

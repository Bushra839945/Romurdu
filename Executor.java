import java.util.*;

public class Executor {
    static class Frame {                                    // one frame per function call
        Map<String, Object> vars = new HashMap<>();
        int retPc;
        String retVar;
    }

    static boolean isString(String s) {
        return s != null && s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"");
    }

    static Object val(String s, Map<String, Object> mem) {
        if (Optimizer.isNum(s)) return Integer.parseInt(s);
        if (isString(s)) return s.substring(1, s.length() - 1);
        if (!mem.containsKey(s)) throw new RuntimeException("Runtime Error: '" + s + "' ki value nahi mili");
        return mem.get(s);
    }

    static String show(Object v) {
        if (v instanceof List<?> list) {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(", ");
                Object x = list.get(i);
                sb.append(x instanceof String ? "\"" + x + "\"" : show(x));
            }
            return sb.append("]").toString();
        }
        return String.valueOf(v);
    }

    static int num(Object o, String op) {
        if (o instanceof Integer i) return i;
        throw new RuntimeException("Runtime Error: '" + op + "' sirf numbers par chalta hai");
    }

    static Object calc(String op, Object x, Object y) {
        if (op.equals("+") && (x instanceof String || y instanceof String)) return show(x) + show(y);
        if (op.equals("==")) return x.equals(y) ? 1 : 0;
        int a = num(x, op), b = num(y, op);
        switch (op) {
            case "+":  return a + b;
            case "-":  return a - b;
            case "*":  return a * b;
            case "/":
                if (b == 0) throw new RuntimeException("Runtime Error: zero se divide nahi kar sakte");
                return a / b;
            case "<":  return a < b ? 1 : 0;
            case ">":  return a > b ? 1 : 0;
            case "<=": return a <= b ? 1 : 0;
            case ">=": return a >= b ? 1 : 0;
        }
        throw new RuntimeException("Unknown operator " + op);
    }

    @SuppressWarnings("unchecked")
    static void run(List<TAC> code) {
        Map<String, Integer> labels = new HashMap<>();
        Map<String, Integer> funcAt = new HashMap<>();
        Map<String, String[]> funcParams = new HashMap<>();
        for (int i = 0; i < code.size(); i++) {
            TAC t = code.get(i);
            if (t.op.equals("label")) labels.put(t.res, i);
            if (t.op.equals("func")) {
                funcAt.put(t.res, i);
                funcParams.put(t.res, t.a.isEmpty() ? new String[0] : t.a.split(","));
            }
        }

        Deque<Frame> stack = new ArrayDeque<>();
        Frame cur = new Frame();
        List<Object> args = new ArrayList<>();
        int pc = 0, steps = 0;

        while (pc < code.size()) {
            if (++steps > 1_000_000) throw new RuntimeException("Runtime Error: infinite loop lag raha hai");
            TAC t = code.get(pc);
            Map<String, Object> mem = cur.vars;

            switch (t.op) {
                case "label": case "func": break;
                case "halt":  return;
                case "goto":  pc = labels.get(t.res); continue;
                case "iffalse": {
                    Object c = val(t.a, mem);
                    if (c instanceof Integer n && n == 0) { pc = labels.get(t.res); continue; }
                    break;
                }
                case "print":  System.out.println(show(val(t.a, mem))); break;
                case "=":      mem.put(t.res, val(t.a, mem)); break;
                case "newarr": mem.put(t.res, new ArrayList<Object>()); break;
                case "append": ((List<Object>) mem.get(t.res)).add(val(t.a, mem)); break;
                case "index": {
                    Object arr = val(t.a, mem);
                    int idx = num(val(t.b, mem), "[ ]");
                    if (arr instanceof List<?> list) {
                        if (idx < 0 || idx >= list.size())
                            throw new RuntimeException("Runtime Error: index " + idx + " array ki range se bahar hai");
                        mem.put(t.res, list.get(idx));
                    } else if (arr instanceof String str) {
                        if (idx < 0 || idx >= str.length())
                            throw new RuntimeException("Runtime Error: index " + idx + " string ki range se bahar hai");
                        mem.put(t.res, String.valueOf(str.charAt(idx)));
                    } else {
                        throw new RuntimeException("Runtime Error: '[ ]' sirf array ya string par chalta hai");
                    }
                    break;
                }
                case "setidx": {
                    Object arr = val(t.res, mem);
                    int idx = num(val(t.a, mem), "[ ]");
                    if (!(arr instanceof List))
                        throw new RuntimeException("Runtime Error: '" + t.res + "' array nahi hai");
                    List<Object> list = (List<Object>) arr;
                    if (idx < 0 || idx >= list.size())
                        throw new RuntimeException("Runtime Error: index " + idx + " array ki range se bahar hai");
                    list.set(idx, val(t.b, mem));
                    break;
                }
                case "param": args.add(val(t.a, mem)); break;
                case "call": {
                    int n = Integer.parseInt(t.b);
                    List<Object> actual = new ArrayList<>(args.subList(args.size() - n, args.size()));
                    args.subList(args.size() - n, args.size()).clear();
                    if (t.a.equals("lambai")) {
                        Object v = actual.get(0);
                        if (v instanceof List<?> l) mem.put(t.res, l.size());
                        else if (v instanceof String str) mem.put(t.res, str.length());
                        else throw new RuntimeException("Runtime Error: lambai() sirf array ya string par chalta hai");
                        break;
                    }
                    if (stack.size() > 2000) throw new RuntimeException("Runtime Error: bohot zyada recursion");
                    Frame f = new Frame();
                    String[] ps = funcParams.get(t.a);
                    for (int k = 0; k < ps.length; k++) f.vars.put(ps[k], actual.get(k));
                    f.retPc = pc + 1;
                    f.retVar = t.res;
                    stack.push(cur);
                    cur = f;
                    pc = funcAt.get(t.a);
                    continue;
                }
                case "return": {
                    if (stack.isEmpty()) throw new RuntimeException("Runtime Error: 'wapas' function ke bahar chal gaya");
                    Object r = val(t.a, mem);
                    int back = cur.retPc;
                    String rv = cur.retVar;
                    cur = stack.pop();
                    cur.vars.put(rv, r);
                    pc = back;
                    continue;
                }
                default:
                    mem.put(t.res, calc(t.op, val(t.a, mem), val(t.b, mem)));
            }
            pc++;
        }
    }
}

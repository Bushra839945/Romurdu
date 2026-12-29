import java.io.*;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.util.*;

// Runs all compiler phases and collects the output of each phase as text (used by the GUI).
public class Pipeline {

    static class Result {
        // 0 tokens, 1 AST, 2 symbols, 3 TAC, 4 optimized TAC, 5 program output
        String[] text = {"", "", "", "", "", ""};
        String error = null;     // error message, or null if everything worked
        int errorPhase = -1;     // index of the phase where the error happened
    }

    static Result run(String code) {
        Result r = new Result();
        int phase = 0;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            List<Token> tokens = Lexer.tokenize(code);
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("%-6s%-10s%s\n", "LINE", "TYPE", "VALUE"));
            for (Token t : tokens) sb.append(String.format("%-6d%-10s%s\n", t.line, t.type, t.value));
            r.text[0] = sb.toString();

            phase = 1;
            List<AST.Stmt> ast = new Parser(tokens).parseProgram();
            r.text[1] = astText(ast);

            phase = 2;
            Semantic sem = new Semantic();
            sem.check(ast);
            r.text[2] = symbolText(sem);

            phase = 3;
            List<TAC> tac = new TACGen().generate(ast);
            r.text[3] = join(tac);

            phase = 4;
            List<TAC> opt = Optimizer.optimize(tac);
            r.text[4] = join(opt);

            phase = 5;
            System.setOut(new PrintStream(buf, true, StandardCharsets.UTF_8));   // capture the program's output
            Executor.run(opt);
        } catch (RuntimeException e) {
            r.error = e.getMessage() != null ? e.getMessage() : e.toString();
            r.errorPhase = phase;
        } finally {
            System.setOut(oldOut);
            r.text[5] = buf.toString(StandardCharsets.UTF_8);
        }
        return r;
    }

    // Compares two lists of lines (longest common subsequence).
    // Returns {changedInA, changedInB}: true where a line has no match on the other side.
    static boolean[][] diff(String[] a, String[] b) {
        int n = a.length, m = b.length;
        int[][] dp = new int[n + 1][m + 1];
        for (int i = n - 1; i >= 0; i--)
            for (int j = m - 1; j >= 0; j--)
                dp[i][j] = a[i].equals(b[j]) ? dp[i + 1][j + 1] + 1 : Math.max(dp[i + 1][j], dp[i][j + 1]);
        boolean[] chA = new boolean[n], chB = new boolean[m];
        int i = 0, j = 0;
        while (i < n && j < m) {
            if (a[i].equals(b[j])) { i++; j++; }
            else if (dp[i + 1][j] >= dp[i][j + 1]) chA[i++] = true;
            else chB[j++] = true;
        }
        while (i < n) chA[i++] = true;
        while (j < m) chB[j++] = true;
        return new boolean[][] {chA, chB};
    }

    static String[] lines(String text) {
        return text.isEmpty() ? new String[0] : text.split("\n");
    }

    static String join(List<TAC> code) {
        StringBuilder sb = new StringBuilder();
        for (TAC t : code) sb.append(t).append('\n');
        return sb.toString();
    }

    static String symbolText(Semantic sem) {
        StringBuilder sb = new StringBuilder("Global variables: " + sem.symbols + "\n");
        if (!sem.funcs.isEmpty()) {
            sb.append("\nFunctions (name = number of parameters): ").append(sem.funcs).append("\n");
            sem.localTables.forEach((name, vars) ->
                sb.append("  ").append(name).append(" variables: ").append(vars).append("\n"));
        }
        return sb.toString();
    }

    // ---- AST as an indented tree ----
    static String astText(List<AST.Stmt> ast) {
        StringBuilder sb = new StringBuilder();
        for (AST.Stmt s : ast) node(s, "", "", sb);
        return sb.toString();
    }

    static boolean isNode(Object o) { return o != null && o.getClass().isRecord(); }

    static void node(Object n, String label, String ind, StringBuilder sb) {
        StringBuilder head = new StringBuilder(ind + label + n.getClass().getSimpleName());
        List<String> names = new ArrayList<>();
        List<Object> kids = new ArrayList<>();
        try {
            for (RecordComponent rc : n.getClass().getRecordComponents()) {
                Object v = rc.getAccessor().invoke(n);
                String name = rc.getName();
                if (name.equals("line")) continue;
                if (isNode(v) || (v instanceof List<?> l && !l.isEmpty() && isNode(l.get(0)))) {
                    names.add(name);
                    kids.add(v);
                } else {
                    head.append(' ').append(name).append('=').append(v);
                }
            }
        } catch (ReflectiveOperationException e) {
            head.append(" ?");
        }
        sb.append(head).append('\n');
        for (int i = 0; i < kids.size(); i++) {
            Object v = kids.get(i);
            if (v instanceof List<?> list) {
                sb.append(ind).append("  ").append(names.get(i)).append(":\n");
                for (Object x : list) node(x, "", ind + "    ", sb);
            } else {
                node(v, names.get(i) + ": ", ind + "  ", sb);
            }
        }
    }
}

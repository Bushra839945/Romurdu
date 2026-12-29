import java.nio.file.*;
import java.util.*;

public class Main {
    public static void main(String[] args) {
        try {
            String file = args.length > 0 ? args[0] : "program.urdu";
            String code = Files.readString(Path.of(file));

            System.out.println("=== 1. LEXER (Tokens) ===");
            List<Token> tokens = Lexer.tokenize(code);
            System.out.println(tokens);

            System.out.println("\n=== 2. PARSER (AST) ===");
            List<AST.Stmt> ast = new Parser(tokens).parseProgram();
            ast.forEach(System.out::println);

            System.out.println("\n=== 3. SEMANTIC (Symbol Table) ===");
            Semantic sem = new Semantic();
            sem.check(ast);
            System.out.println("Global variables: " + sem.symbols);
            if (!sem.funcs.isEmpty()) {
                System.out.println("Functions: " + sem.funcs + "  (name=parameters)");
                sem.localTables.forEach((name, vars) -> System.out.println("  " + name + " variables: " + vars));
            }

            System.out.println("\n=== 4. THREE-ADDRESS CODE ===");
            List<TAC> tac = new TACGen().generate(ast);
            tac.forEach(System.out::println);

            System.out.println("\n=== 5. OPTIMIZED CODE ===");
            List<TAC> opt = Optimizer.optimize(tac);
            opt.forEach(System.out::println);

            System.out.println("\n=== 6. OUTPUT ===");
            Executor.run(opt);

        } catch (java.io.IOException e) {
            System.out.println("program file nahi mili (project root mein honi chahiye)");
        } catch (RuntimeException e) {
            System.out.println("\n" + e.getMessage());
        }
    }
}

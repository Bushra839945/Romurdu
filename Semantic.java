import java.util.*;

public class Semantic {
    static final Set<String> BUILTINS = Set.of("lambai");       // lambai(x) = length

    Set<String> symbols = new LinkedHashSet<>();                // global symbol table
    Map<String, Integer> funcs = new LinkedHashMap<>();         // function name -> number of parameters
    Map<String, Set<String>> localTables = new LinkedHashMap<>(); // function name -> its variables
    Set<String> local = null;
    boolean inFunc = false;

    RuntimeException err(int line, String msg) {
        return new RuntimeException("Semantic Error (line " + line + "): " + msg);
    }

    Set<String> cur() { return inFunc ? local : symbols; }

    void needVar(String name, int line) {
        if (!cur().contains(name))
            throw err(line, "variable '" + name + "' declare nahi kiya gaya");
    }

    void check(List<AST.Stmt> prog) {
        for (AST.Stmt s : prog) {                               // pass 1: register functions
            if (s instanceof AST.FuncDef f) {
                if (funcs.containsKey(f.name()) || BUILTINS.contains(f.name()))
                    throw err(f.line(), "function '" + f.name() + "' pehle se maujood hai");
                funcs.put(f.name(), f.params().size());
            }
        }
        for (AST.Stmt s : prog) {                               // pass 2: check everything
            if (s instanceof AST.FuncDef f) function(f); else stmt(s);
        }
    }

    void function(AST.FuncDef f) {
        inFunc = true;
        local = new LinkedHashSet<>();
        for (String name : f.params())
            if (!local.add(name)) throw err(f.line(), "parameter '" + name + "' do baar likha hai");
        block(f.body());
        localTables.put(f.name(), local);
        inFunc = false;
        local = null;
    }

    void block(List<AST.Stmt> list) { for (AST.Stmt s : list) stmt(s); }

    void stmt(AST.Stmt s) {
        if (s instanceof AST.Let l) {
            expr(l.value());
            if (!cur().add(l.name()))
                throw err(l.line(), "variable '" + l.name() + "' pehle se declare hai");
        } else if (s instanceof AST.Assign a) {
            expr(a.value());
            needVar(a.name(), a.line());
        } else if (s instanceof AST.IndexAssign ia) {
            needVar(ia.name(), ia.line());
            expr(ia.index());
            expr(ia.value());
        } else if (s instanceof AST.Print p) {
            expr(p.value());
        } else if (s instanceof AST.ExprStmt es) {
            expr(es.expr());
        } else if (s instanceof AST.If i) {
            expr(i.cond()); block(i.thenB()); block(i.elseB());
        } else if (s instanceof AST.While w) {
            expr(w.cond()); block(w.body());
        } else if (s instanceof AST.Return r) {
            if (!inFunc) throw err(r.line(), "'wapas' sirf function ke andar use ho sakta hai");
            expr(r.value());
        } else if (s instanceof AST.FuncDef f) {
            throw err(f.line(), "function sirf program ke top level par bana sakte hain");
        }
    }

    void expr(AST.Expr e) {
        if (e instanceof AST.Var v) {
            needVar(v.name(), v.line());
        } else if (e instanceof AST.BinOp b) {
            expr(b.left()); expr(b.right());
        } else if (e instanceof AST.ArrayLit a) {
            for (AST.Expr x : a.items()) expr(x);
        } else if (e instanceof AST.Index ix) {
            expr(ix.array()); expr(ix.index());
        } else if (e instanceof AST.Call c) {
            Integer n = BUILTINS.contains(c.name()) ? Integer.valueOf(1) : funcs.get(c.name());
            if (n == null) throw err(c.line(), "function '" + c.name() + "' define nahi kiya gaya");
            if (n != c.args().size())
                throw err(c.line(), "function '" + c.name() + "' ko " + n + " arguments chahiye, " + c.args().size() + " diye gaye");
            for (AST.Expr a : c.args()) expr(a);
        }
    }
}

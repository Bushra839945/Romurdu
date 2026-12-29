import java.util.*;

public class TACGen {
    List<TAC> code = new ArrayList<>();      // main program
    List<TAC> funcs = new ArrayList<>();     // function bodies (placed after 'halt')
    int tmp = 0, lbl = 0;

    String newTemp()  { return "t" + (++tmp); }
    String newLabel() { return "L" + (++lbl); }
    void emit(String op, String a, String b, String res) { code.add(new TAC(op, a, b, res)); }

    List<TAC> generate(List<AST.Stmt> prog) {
        for (AST.Stmt s : prog) stmt(s);
        emit("halt", null, null, null);
        code.addAll(funcs);
        return code;
    }

    void stmt(AST.Stmt s) {
        if (s instanceof AST.Let l) {
            emit("=", expr(l.value()), null, l.name());
        } else if (s instanceof AST.Assign a) {
            emit("=", expr(a.value()), null, a.name());
        } else if (s instanceof AST.IndexAssign ia) {
            String idx = expr(ia.index());
            String v = expr(ia.value());
            emit("setidx", idx, v, ia.name());
        } else if (s instanceof AST.Print p) {
            emit("print", expr(p.value()), null, null);
        } else if (s instanceof AST.ExprStmt es) {
            expr(es.expr());
        } else if (s instanceof AST.Return r) {
            emit("return", expr(r.value()), null, null);
        } else if (s instanceof AST.If i) {
            String c = expr(i.cond());
            String lElse = newLabel(), lEnd = newLabel();
            emit("iffalse", c, null, lElse);
            for (AST.Stmt x : i.thenB()) stmt(x);
            emit("goto", null, null, lEnd);
            emit("label", null, null, lElse);
            for (AST.Stmt x : i.elseB()) stmt(x);
            emit("label", null, null, lEnd);
        } else if (s instanceof AST.While w) {
            String lStart = newLabel(), lEnd = newLabel();
            emit("label", null, null, lStart);
            String c = expr(w.cond());
            emit("iffalse", c, null, lEnd);
            for (AST.Stmt x : w.body()) stmt(x);
            emit("goto", null, null, lStart);
            emit("label", null, null, lEnd);
        } else if (s instanceof AST.FuncDef f) {
            List<TAC> saved = code;
            code = funcs;                                   // emit the body into the function section
            emit("func", String.join(",", f.params()), null, f.name());
            for (AST.Stmt x : f.body()) stmt(x);
            emit("return", "0", null, null);                // default return value
            code = saved;
        }
    }

    String expr(AST.Expr e) {
        if (e instanceof AST.Num n) return String.valueOf(n.value());
        if (e instanceof AST.Str s) return "\"" + s.value() + "\"";
        if (e instanceof AST.Var v) return v.name();
        if (e instanceof AST.ArrayLit al) {
            String t = newTemp();
            emit("newarr", null, null, t);
            for (AST.Expr item : al.items()) emit("append", expr(item), null, t);
            return t;
        }
        if (e instanceof AST.Index ix) {
            String arr = expr(ix.array());
            String idx = expr(ix.index());
            String t = newTemp();
            emit("index", arr, idx, t);
            return t;
        }
        if (e instanceof AST.Call c) {
            List<String> args = new ArrayList<>();
            for (AST.Expr a : c.args()) args.add(expr(a));  // evaluate all arguments first
            for (String a : args) emit("param", a, null, null);
            String t = newTemp();
            emit("call", c.name(), String.valueOf(args.size()), t);
            return t;
        }
        AST.BinOp b = (AST.BinOp) e;
        String l = expr(b.left()), r = expr(b.right());
        String t = newTemp();
        emit(b.op(), l, r, t);
        return t;
    }
}

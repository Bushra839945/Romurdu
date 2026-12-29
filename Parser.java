import java.util.*;

public class Parser {
    List<Token> toks;
    int p = 0;
    Parser(List<Token> toks) { this.toks = toks; }

    Token peek() { return toks.get(p); }
    Token next() { return toks.get(p++); }

    boolean is(String type, String val) {
        Token t = peek();
        return t.type.equals(type) && (val == null || t.value.equals(val));
    }

    Token expect(String type, String val) {
        if (!is(type, val))
            throw new RuntimeException("Syntax Error (line " + peek().line + "): '"
                + (val != null ? val : type) + "' chahiye tha, lekin '" + peek().value + "' mila");
        return next();
    }

    List<AST.Stmt> parseProgram() {
        List<AST.Stmt> list = new ArrayList<>();
        while (!is("EOF", null)) list.add(stmt());
        return list;
    }

    List<AST.Stmt> block() {
        expect("LBRACE", null);
        List<AST.Stmt> list = new ArrayList<>();
        while (!is("RBRACE", null)) list.add(stmt());
        expect("RBRACE", null);
        return list;
    }

    // arguments of a call, after '(' has been consumed
    List<AST.Expr> argList() {
        List<AST.Expr> args = new ArrayList<>();
        if (!is("RPAREN", null)) {
            args.add(expr());
            while (is("COMMA", null)) { next(); args.add(expr()); }
        }
        expect("RPAREN", null);
        return args;
    }

    AST.Stmt stmt() {
        Token t = peek();
        if (is("KEYWORD", "rakho")) {
            next();
            Token id = expect("ID", null);
            expect("OP", "=");
            return new AST.Let(id.value, expr(), id.line);
        }
        if (is("KEYWORD", "likho")) {
            next();
            expect("LPAREN", null);
            AST.Expr e = expr();
            expect("RPAREN", null);
            return new AST.Print(e);
        }
        if (is("KEYWORD", "agar")) {
            next();
            AST.Expr c = expr();
            List<AST.Stmt> thenB = block();
            List<AST.Stmt> elseB = new ArrayList<>();
            if (is("KEYWORD", "warna")) { next(); elseB = block(); }
            return new AST.If(c, thenB, elseB);
        }
        if (is("KEYWORD", "jabtak")) {
            next();
            AST.Expr c = expr();
            return new AST.While(c, block());
        }
        if (is("KEYWORD", "kaam")) {
            Token kw = next();
            Token name = expect("ID", null);
            expect("LPAREN", null);
            List<String> params = new ArrayList<>();
            if (!is("RPAREN", null)) {
                params.add(expect("ID", null).value);
                while (is("COMMA", null)) { next(); params.add(expect("ID", null).value); }
            }
            expect("RPAREN", null);
            return new AST.FuncDef(name.value, params, block(), kw.line);
        }
        if (is("KEYWORD", "wapas")) {
            Token kw = next();
            return new AST.Return(expr(), kw.line);
        }
        if (is("ID", null)) {
            Token id = next();
            if (is("LPAREN", null)) {                       // function call as a statement
                next();
                return new AST.ExprStmt(new AST.Call(id.value, argList(), id.line));
            }
            if (is("LBRACKET", null)) {                     // arr[i] = value
                next();
                AST.Expr idx = expr();
                expect("RBRACKET", null);
                expect("OP", "=");
                return new AST.IndexAssign(id.value, idx, expr(), id.line);
            }
            expect("OP", "=");
            return new AST.Assign(id.value, expr(), id.line);
        }
        throw new RuntimeException("Syntax Error (line " + t.line + "): unexpected '" + t.value + "'");
    }

    AST.Expr expr() {
        AST.Expr l = arith();
        if (is("OP", "<") || is("OP", ">") || is("OP", "<=") || is("OP", ">=") || is("OP", "==")) {
            String op = next().value;
            return new AST.BinOp(op, l, arith());
        }
        return l;
    }

    AST.Expr arith() {
        AST.Expr l = term();
        while (is("OP", "+") || is("OP", "-")) {
            String op = next().value;
            l = new AST.BinOp(op, l, term());
        }
        return l;
    }

    AST.Expr term() {
        AST.Expr l = factor();
        while (is("OP", "*") || is("OP", "/")) {
            String op = next().value;
            l = new AST.BinOp(op, l, factor());
        }
        return l;
    }

    AST.Expr factor() {
        AST.Expr e = primary();
        while (is("LBRACKET", null)) {                      // arr[i]
            next();
            AST.Expr idx = expr();
            expect("RBRACKET", null);
            e = new AST.Index(e, idx);
        }
        return e;
    }

    AST.Expr primary() {
        Token t = next();
        if (t.type.equals("NUMBER")) return new AST.Num(Integer.parseInt(t.value));
        if (t.type.equals("STRING")) return new AST.Str(t.value.substring(1, t.value.length() - 1));
        if (t.type.equals("ID")) {
            if (is("LPAREN", null)) { next(); return new AST.Call(t.value, argList(), t.line); }
            return new AST.Var(t.value, t.line);
        }
        if (t.type.equals("LBRACKET")) {                    // array literal [1, 2, 3]
            List<AST.Expr> items = new ArrayList<>();
            if (!is("RBRACKET", null)) {
                items.add(expr());
                while (is("COMMA", null)) { next(); items.add(expr()); }
            }
            expect("RBRACKET", null);
            return new AST.ArrayLit(items);
        }
        if (t.type.equals("LPAREN")) {
            AST.Expr e = expr();
            expect("RPAREN", null);
            return e;
        }
        throw new RuntimeException("Syntax Error (line " + t.line + "): unexpected '" + t.value + "'");
    }
}

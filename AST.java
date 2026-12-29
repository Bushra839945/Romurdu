import java.util.*;

public class AST {
    interface Expr {}
    record Num(int value) implements Expr {}
    record Str(String value) implements Expr {}
    record Var(String name, int line) implements Expr {}
    record BinOp(String op, Expr left, Expr right) implements Expr {}
    record ArrayLit(List<Expr> items) implements Expr {}
    record Index(Expr array, Expr index) implements Expr {}
    record Call(String name, List<Expr> args, int line) implements Expr {}

    interface Stmt {}
    record Let(String name, Expr value, int line) implements Stmt {}
    record Assign(String name, Expr value, int line) implements Stmt {}
    record IndexAssign(String name, Expr index, Expr value, int line) implements Stmt {}
    record Print(Expr value) implements Stmt {}
    record ExprStmt(Expr expr) implements Stmt {}
    record If(Expr cond, List<Stmt> thenB, List<Stmt> elseB) implements Stmt {}
    record While(Expr cond, List<Stmt> body) implements Stmt {}
    record FuncDef(String name, List<String> params, List<Stmt> body, int line) implements Stmt {}
    record Return(Expr value, int line) implements Stmt {}
}

public class TAC {
    String op, a, b, res;
    TAC(String op, String a, String b, String res) {
        this.op = op; this.a = a; this.b = b; this.res = res;
    }
    public String toString() {
        switch (op) {
            case "=":       return res + " = " + a;
            case "print":   return "print " + a;
            case "label":   return res + ":";
            case "goto":    return "goto " + res;
            case "iffalse": return "iffalse " + a + " goto " + res;
            case "newarr":  return res + " = []";
            case "append":  return "append " + res + ", " + a;
            case "index":   return res + " = " + a + "[" + b + "]";
            case "setidx":  return res + "[" + a + "] = " + b;
            case "param":   return "param " + a;
            case "call":    return res + " = call " + a + ", " + b;
            case "return":  return "return " + a;
            case "func":    return "func " + res + "(" + a + "):";
            case "halt":    return "halt";
            default:        return res + " = " + a + " " + op + " " + b;
        }
    }
}

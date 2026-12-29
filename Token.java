public class Token {
    String type, value;
    int line;
    Token(String type, String value, int line) {
        this.type = type; this.value = value; this.line = line;
    }
    public String toString() { return "(" + type + ", " + value + ")"; }
}

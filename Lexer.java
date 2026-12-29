import java.util.*;
import java.util.regex.*;

public class Lexer {
    static String[][] SPEC = {
        {"STRING",   "\"[^\"\\n]*\""},
        {"NUMBER",   "\\d+"},
        {"KEYWORD",  "(rakho|agar|warna|jabtak|likho|kaam|wapas)\\b"},
        {"ID",       "[A-Za-z_]\\w*"},
        {"OP",       "==|<=|>=|[+\\-*/<>=]"},
        {"LBRACE",   "\\{"}, {"RBRACE", "\\}"},
        {"LPAREN",   "\\("}, {"RPAREN", "\\)"},
        {"LBRACKET", "\\["}, {"RBRACKET", "\\]"},
        {"COMMA",    ","},
        {"NEWLINE",  "\\n"},
        {"SKIP",     "[ \\t\\r]+"}
    };

    public static List<Token> tokenize(String code) {
        List<Token> tokens = new ArrayList<>();
        Pattern[] pats = new Pattern[SPEC.length];
        for (int i = 0; i < SPEC.length; i++) pats[i] = Pattern.compile(SPEC[i][1]);

        int pos = 0, line = 1;
        while (pos < code.length()) {
            boolean matched = false;
            for (int i = 0; i < SPEC.length; i++) {
                Matcher m = pats[i].matcher(code);
                m.region(pos, code.length());
                if (m.lookingAt()) {
                    String type = SPEC[i][0];
                    if (type.equals("NEWLINE")) line++;
                    else if (!type.equals("SKIP")) tokens.add(new Token(type, m.group(), line));
                    pos = m.end();
                    matched = true;
                    break;
                }
            }
            if (!matched)
                throw new RuntimeException("Lexer Error (line " + line + "): unknown character '" + code.charAt(pos) + "'");
        }
        tokens.add(new Token("EOF", "", line));
        return tokens;
    }
}

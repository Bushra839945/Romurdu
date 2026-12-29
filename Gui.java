import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Element;
import javax.swing.text.Highlighter;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyleContext;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The window. All the content lives in GuiPanel (below).
public class Gui extends JFrame {

    public Gui() {
        super("Romurdu Compiler");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setContentPane(new GuiPanel());
        setSize(1200, 740);
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // keep the default look
        }
        SwingUtilities.invokeLater(() -> new Gui().setVisible(true));
    }
}

class GuiPanel extends JPanel {

    static final String FONT = Font.MONOSPACED;
    static final int SIZE = 15;
    static final Font MONO = new Font(FONT, Font.PLAIN, SIZE);

    // groups: 1 = string, 2 = keyword, 3 = built-in function, 4 = number
    static final Pattern TOKENS = Pattern.compile(
        "(\"[^\"\\n]*\")|\\b(rakho|agar|warna|jabtak|likho|kaam|wapas)\\b|\\b(lambai)\\b|\\b(\\d+)\\b");

    static final String[] TAB_TITLES = {
        "1. Lexer (Tokens)", "2. Parser (AST)", "3. Semantic (Symbols)",
        "4. Three-Address Code", "5. Optimizer", "6. Output"
    };
    static final String[] PHASE_NAMES = {
        "1 Lexer", "2 Parser", "3 Semantic", "4 TAC", "5 Optimizer", "6 Execute"
    };

    // ready-made example programs (name, code)
    static final String[][] SAMPLES = {
        {"Basic program", """
            rakho x = 5 + 3
            rakho y = x * 2
            likho(y)
            """},
        {"Loop (jabtak)", """
            rakho i = 1
            jabtak i <= 3 {
                likho(i)
                i = i + 1
            }
            """},
        {"Condition (agar / warna)", """
            rakho x = 10
            agar x > 5 {
                likho("bara")
            } warna {
                likho("chhota")
            }
            """},
        {"Strings", """
            rakho naam = "Bushra"
            rakho salam = "Assalam o Alaikum " + naam
            likho(salam)
            likho(lambai(naam))
            likho(naam[0])
            """},
        {"Arrays", """
            rakho a = [10, 20, 30]
            likho(a)
            a[1] = 99
            likho(a)
            rakho i = 0
            rakho total = 0
            jabtak i < lambai(a) {
                total = total + a[i]
                i = i + 1
            }
            likho(total)
            """},
        {"Functions", """
            kaam jama(a, b) {
                wapas a + b
            }
            kaam factorial(n) {
                agar n <= 1 {
                    wapas 1
                }
                wapas n * factorial(n - 1)
            }
            likho(jama(2, 3))
            likho(factorial(5))
            """},
        {"Array + function", """
            kaam sabse_bara(arr) {
                rakho big = arr[0]
                rakho i = 1
                jabtak i < lambai(arr) {
                    agar arr[i] > big {
                        big = arr[i]
                    }
                    i = i + 1
                }
                wapas big
            }
            rakho marks = [45, 78, 92, 60]
            likho("Sabse zyada marks:")
            likho(sabse_bara(marks))
            """},
        {"Error: lexical", """
            rakho x = 5 @ 3
            """},
        {"Error: syntax", """
            rakho = x 5
            """},
        {"Error: semantic", """
            rakho x = 5
            likho(z)
            """}
    };

    // ---- colour themes ----
    static class Theme {
        final Color bg, fg, keyword, string, number, builtin, gutterBg, gutterFg, removed, added, errorLine;
        Theme(Color bg, Color fg, Color keyword, Color string, Color number, Color builtin,
              Color gutterBg, Color gutterFg, Color removed, Color added, Color errorLine) {
            this.bg = bg; this.fg = fg; this.keyword = keyword; this.string = string;
            this.number = number; this.builtin = builtin; this.gutterBg = gutterBg;
            this.gutterFg = gutterFg; this.removed = removed; this.added = added; this.errorLine = errorLine;
        }
    }

    static final Theme LIGHT = new Theme(
        Color.WHITE, new Color(30, 30, 30), new Color(142, 36, 170), new Color(42, 130, 42),
        new Color(21, 101, 192), new Color(0, 128, 128), new Color(240, 240, 240), Color.GRAY,
        new Color(255, 205, 205), new Color(200, 240, 200), new Color(255, 200, 200));

    static final Theme DARK = new Theme(
        new Color(30, 30, 30), new Color(212, 212, 212), new Color(197, 134, 192), new Color(206, 145, 120),
        new Color(181, 206, 168), new Color(78, 201, 176), new Color(37, 37, 38), new Color(133, 133, 133),
        new Color(110, 40, 40), new Color(35, 95, 45), new Color(120, 40, 40));

    // ---- components ----
    final JTextPane editor = new JTextPane();
    final JTextArea lineNumbers = new JTextArea("1");
    final JTextArea[] areas = new JTextArea[TAB_TITLES.length];
    final JTextArea beforeArea = new JTextArea();          // "before" side of the optimizer tab
    final JTabbedPane tabs = new JTabbedPane();
    final JLabel status = new JLabel("Ready. Write a program and press Run (F5).");
    final JLabel[] phaseBoxes = new JLabel[PHASE_NAMES.length];
    final JToggleButton darkToggle = new JToggleButton("Dark mode");

    Theme theme = LIGHT;
    Pipeline.Result last = null;
    javax.swing.Timer anim = null;
    int animStep = 0;
    boolean colorizePending = false;

    GuiPanel() {
        super(new BorderLayout());

        // ---- code editor (coloured) with line numbers ----
        StyledDocument doc = editor.getStyledDocument();
        Style def = doc.getStyle(StyleContext.DEFAULT_STYLE);
        StyleConstants.setFontFamily(def, FONT);
        StyleConstants.setFontSize(def, SIZE);
        editor.setFont(MONO);
        editor.setMargin(new Insets(6, 8, 6, 8));

        lineNumbers.setFont(MONO);
        lineNumbers.setEditable(false);
        lineNumbers.setFocusable(false);
        lineNumbers.setMargin(new Insets(6, 8, 6, 8));

        doc.addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e)  { updateLineNumbers(); scheduleColorize(); }
            public void removeUpdate(DocumentEvent e)  { updateLineNumbers(); scheduleColorize(); }
            public void changedUpdate(DocumentEvent e) { }
        });
        editor.setText(SAMPLES[0][1]);

        JScrollPane editorPane = new JScrollPane(editor);
        editorPane.setRowHeaderView(lineNumbers);
        editorPane.setBorder(BorderFactory.createTitledBorder("Romurdu code"));

        // ---- one tab per phase (the optimizer tab shows before and after) ----
        for (int i = 0; i < TAB_TITLES.length; i++) {
            areas[i] = outputArea();
        }
        beforeArea.setEditable(false);
        beforeArea.setFont(MONO);
        beforeArea.setMargin(new Insets(6, 8, 6, 8));

        JScrollPane beforeScroll = new JScrollPane(beforeArea);
        beforeScroll.setBorder(BorderFactory.createTitledBorder("Before: three-address code"));
        JScrollPane afterScroll = new JScrollPane(areas[4]);
        afterScroll.setBorder(BorderFactory.createTitledBorder("After: optimized code"));
        JSplitPane optSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, beforeScroll, afterScroll);
        optSplit.setResizeWeight(0.5);
        JLabel legend = new JLabel("  Red = removed or changed by the optimizer      Green = new or simplified line");
        legend.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        JPanel optPanel = new JPanel(new BorderLayout());
        optPanel.add(optSplit, BorderLayout.CENTER);
        optPanel.add(legend, BorderLayout.SOUTH);

        for (int i = 0; i < TAB_TITLES.length; i++) {
            tabs.addTab(TAB_TITLES[i], i == 4 ? optPanel : new JScrollPane(areas[i]));
        }

        // ---- toolbar ----
        String[] names = new String[SAMPLES.length];
        for (int i = 0; i < SAMPLES.length; i++) names[i] = SAMPLES[i][0];
        JComboBox<String> samples = new JComboBox<>(names);
        samples.addActionListener(e -> {
            editor.setText(SAMPLES[samples.getSelectedIndex()][1]);
            editor.getHighlighter().removeAllHighlights();
        });
        JButton run = new JButton("Run  (F5)");
        run.setFont(run.getFont().deriveFont(Font.BOLD));
        run.addActionListener(e -> run());
        JButton open = new JButton("Open file...");
        open.addActionListener(e -> openFile());
        JButton save = new JButton("Save file...");
        save.addActionListener(e -> saveFile());
        darkToggle.addActionListener(e -> applyTheme());

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        toolbar.add(new JLabel("Example:"));
        toolbar.add(samples);
        toolbar.add(run);
        toolbar.add(open);
        toolbar.add(save);
        toolbar.add(darkToggle);

        // ---- phase bar: Lexer -> Parser -> ... -> Execute ----
        JPanel phaseBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 4));
        for (int i = 0; i < PHASE_NAMES.length; i++) {
            JLabel box = new JLabel(PHASE_NAMES[i], SwingConstants.CENTER);
            box.setOpaque(true);
            box.setPreferredSize(new Dimension(120, 30));
            box.setBorder(BorderFactory.createLineBorder(new Color(150, 150, 150)));
            box.setFont(box.getFont().deriveFont(Font.BOLD, 13f));
            box.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            box.setToolTipText("Click to open this phase");
            final int index = i;
            box.addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) { tabs.setSelectedIndex(index); }
            });
            phaseBoxes[i] = box;
            phaseBar.add(box);
            if (i < PHASE_NAMES.length - 1) phaseBar.add(new JLabel("\u2192"));
        }
        resetPhases();

        JPanel north = new JPanel(new BorderLayout());
        north.add(toolbar, BorderLayout.NORTH);
        north.add(phaseBar, BorderLayout.CENTER);

        status.setFont(status.getFont().deriveFont(Font.BOLD, 13f));
        status.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, editorPane, tabs);
        split.setResizeWeight(0.40);

        add(north, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);

        // keyboard shortcuts: F5 or Ctrl+Enter
        registerKeyboardAction(e -> run(),
            KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        registerKeyboardAction(e -> run(),
            KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);

        applyTheme();
    }

    JTextArea outputArea() {
        JTextArea a = new JTextArea();
        a.setEditable(false);
        a.setFont(MONO);
        a.setMargin(new Insets(6, 8, 6, 8));
        return a;
    }

    // ---------------- line numbers and syntax colours ----------------

    void updateLineNumbers() {
        int n = editor.getDocument().getDefaultRootElement().getElementCount();
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= n; i++) sb.append(i).append('\n');
        sb.setLength(sb.length() - 1);
        lineNumbers.setText(sb.toString());
    }

    void scheduleColorize() {
        if (colorizePending) return;
        colorizePending = true;
        SwingUtilities.invokeLater(() -> {
            colorizePending = false;
            colorize();
        });
    }

    AttributeSet style(Color c, boolean bold) {
        SimpleAttributeSet a = new SimpleAttributeSet();
        StyleConstants.setForeground(a, c);
        StyleConstants.setBold(a, bold);
        StyleConstants.setFontFamily(a, FONT);
        StyleConstants.setFontSize(a, SIZE);
        return a;
    }

    void colorize() {
        StyledDocument doc = editor.getStyledDocument();
        String text;
        try {
            text = doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            return;
        }
        doc.setCharacterAttributes(0, text.length(), style(theme.fg, false), true);
        Matcher m = TOKENS.matcher(text);
        while (m.find()) {
            AttributeSet s;
            if (m.group(1) != null)      s = style(theme.string, false);
            else if (m.group(2) != null) s = style(theme.keyword, true);
            else if (m.group(3) != null) s = style(theme.builtin, true);
            else                         s = style(theme.number, false);
            doc.setCharacterAttributes(m.start(), m.end() - m.start(), s, false);
        }
        editor.setCharacterAttributes(style(theme.fg, false), true);
    }

    // ---------------- dark mode ----------------

    void applyTheme() {
        theme = darkToggle.isSelected() ? DARK : LIGHT;
        editor.setBackground(theme.bg);
        editor.setForeground(theme.fg);
        editor.setCaretColor(theme.fg);
        lineNumbers.setBackground(theme.gutterBg);
        lineNumbers.setForeground(theme.gutterFg);
        for (JTextArea a : areas) paintArea(a);
        paintArea(beforeArea);
        colorize();
        if (last != null) applyHighlights(last);
    }

    void paintArea(JTextArea a) {
        a.setBackground(theme.bg);
        a.setForeground(theme.fg);
        a.setCaretColor(theme.fg);
    }

    // ---------------- phase bar ----------------

    void resetPhases() {
        for (JLabel b : phaseBoxes) {
            b.setBackground(new Color(225, 225, 225));
            b.setForeground(Color.DARK_GRAY);
        }
    }

    void setPhase(int i, boolean ok) {
        phaseBoxes[i].setBackground(ok ? new Color(46, 160, 67) : new Color(219, 50, 50));
        phaseBoxes[i].setForeground(Color.WHITE);
    }

    // ---------------- run ----------------

    void run() {
        if (anim != null) anim.stop();
        Pipeline.Result r = Pipeline.run(editor.getText());
        last = r;

        for (int i = 0; i < areas.length; i++) areas[i].setText(r.text[i]);
        beforeArea.setText(r.text[3]);
        if (r.error != null) {
            JTextArea a = areas[r.errorPhase];
            a.append((a.getText().isEmpty() ? "" : "\n") + r.error);
        }
        for (JTextArea a : areas) a.setCaretPosition(0);
        beforeArea.setCaretPosition(0);
        applyHighlights(r);

        // animate the phase bar: each phase turns green, a failed one turns red
        resetPhases();
        status.setForeground(Color.DARK_GRAY);
        status.setText("Running...");
        animStep = 0;
        anim = new javax.swing.Timer(250, null);
        anim.addActionListener(e -> {
            boolean failed = r.error != null && animStep == r.errorPhase;
            setPhase(animStep, !failed);
            if (failed || animStep == PHASE_NAMES.length - 1) {
                anim.stop();
                finish(r);
            }
            animStep++;
        });
        anim.start();
    }

    void finish(Pipeline.Result r) {
        if (r.error == null) {
            status.setForeground(new Color(0, 120, 0));
            status.setText("Compiled and ran successfully.");
            tabs.setSelectedIndex(5);
        } else {
            status.setForeground(Color.RED);
            status.setText(r.error);
            tabs.setSelectedIndex(r.errorPhase);
        }
    }

    // ---------------- highlights (error line, optimizer changes) ----------------

    void applyHighlights(Pipeline.Result r) {
        // optimizer: before / after
        beforeArea.getHighlighter().removeAllHighlights();
        areas[4].getHighlighter().removeAllHighlights();
        String[] before = Pipeline.lines(r.text[3]);
        String[] after = Pipeline.lines(r.text[4]);
        boolean[][] d = Pipeline.diff(before, after);
        paintLines(beforeArea, d[0], theme.removed);
        paintLines(areas[4], d[1], theme.added);

        // error line in the editor
        editor.getHighlighter().removeAllHighlights();
        if (r.error != null) highlightErrorLine(r.error);
    }

    void paintLines(JTextArea area, boolean[] changed, Color color) {
        Highlighter.HighlightPainter painter = new DefaultHighlighter.DefaultHighlightPainter(color);
        for (int i = 0; i < changed.length; i++) {
            if (!changed[i]) continue;
            try {
                area.getHighlighter().addHighlight(area.getLineStartOffset(i), area.getLineEndOffset(i), painter);
            } catch (BadLocationException ex) {
                // ignore
            }
        }
    }

    // marks the line named in an error message such as "... (line 3): ..."
    void highlightErrorLine(String error) {
        Matcher m = Pattern.compile("\\(line (\\d+)\\)").matcher(error);
        if (!m.find()) return;
        int line = Integer.parseInt(m.group(1)) - 1;
        Element root = editor.getDocument().getDefaultRootElement();
        if (line < 0 || line >= root.getElementCount()) return;
        Element el = root.getElement(line);
        int start = el.getStartOffset();
        int end = Math.min(el.getEndOffset(), editor.getDocument().getLength());
        try {
            editor.getHighlighter().addHighlight(start, end,
                new DefaultHighlighter.DefaultHighlightPainter(theme.errorLine));
        } catch (BadLocationException ex) {
            // ignore
        }
    }

    // ---------------- files ----------------

    void openFile() {
        JFileChooser fc = new JFileChooser(new File("."));
        fc.setFileFilter(new FileNameExtensionFilter("Romurdu programs (*.urdu)", "urdu"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                editor.setText(Files.readString(fc.getSelectedFile().toPath()));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Could not open the file: " + ex.getMessage());
            }
        }
    }

    void saveFile() {
        JFileChooser fc = new JFileChooser(new File("."));
        fc.setFileFilter(new FileNameExtensionFilter("Romurdu programs (*.urdu)", "urdu"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File f = fc.getSelectedFile();
            if (!f.getName().contains(".")) f = new File(f.getPath() + ".urdu");
            try {
                Files.writeString(f.toPath(), editor.getText());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Could not save the file: " + ex.getMessage());
            }
        }
    }
}

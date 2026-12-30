/*
 *  This file is part of "TweetyProject", a collection of Java libraries for
 *  logical aspects of artificial intelligence and knowledge representation.
 *
 *  TweetyProject is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU Lesser General Public License version 3 as
 *  published by the Free Software Foundation.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU Lesser General Public License for more details.
 *
 *  You should have received a copy of the GNU Lesser General Public License
 *  along with this program. If not, see <http://www.gnu.org/licenses/>.
 *
 *  Copyright 2016 The TweetyProject Team <http://tweetyproject.org/contact/>
 */
package xyz.aspectowl.tptp.tweety;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.tweetyproject.commons.Parser;
import org.tweetyproject.commons.ParserException;
import org.tweetyproject.logics.commons.syntax.Constant;
import org.tweetyproject.logics.commons.syntax.FunctionalTerm;
import org.tweetyproject.logics.commons.syntax.Functor;
import org.tweetyproject.logics.commons.syntax.Predicate;
import org.tweetyproject.logics.commons.syntax.Sort;
import org.tweetyproject.logics.commons.syntax.Variable;
import org.tweetyproject.logics.commons.syntax.interfaces.Term;
import org.tweetyproject.logics.fol.syntax.*;

/**
 * Recursive-descent parser for untyped TPTP FOF. Accepts annotated fof
 * statements and include directives. parseFormula also accepts a bare formula
 * and an optional final period. Variables must be bound. The original default
 * role filter is retained. A filtered single statement returns null.
 *
 * Annotations are skipped with delimiter checking. Arithmetic, distinct objects,
 * system symbols and other TPTP dialects are outside this parser's scope.
 * Includes must stay under the configured directory (default: input file's
 * directory or the working directory for a Reader). Only parse trusted files
 * with includes. Instances retain their signature and are not thread-safe.
 */
public class BetterTPTPParser extends Parser<FolBeliefSet, FolFormula> {
    private static final String DEFAULT_ROLES =
        "axiom|hypothesis|definition|assumption|lemma|theorem|corollary|conjecture|negated_conjecture";
    private FolSignature signature = new FolSignature(true);
    private Pattern names = Pattern.compile(".+");
    private Pattern roles = Pattern.compile(DEFAULT_ROLES);
    private Path includeRoot;

    public BetterTPTPParser() {}
    public void setSignature(FolSignature value) { signature = Objects.requireNonNull(value); }
    public FolSignature getSignature() { return signature; }
    public void setFormulaNames(String regex) { names = Pattern.compile(regex); }
    public void setFormulaRoles(String regex) { roles = Pattern.compile(regex); }
    public void resetFormulaNames() { setFormulaNames(".+"); }
    public void resetFormulaRoles() { setFormulaRoles(DEFAULT_ROLES); }
    public void setIncludePath(String directory) { includeRoot = Paths.get(directory); }

    @Override
    public FolFormula parseFormula(Reader reader) throws IOException, ParserException {
        Session session = new Session(null);
        Input in = new Input(reader, "<formula>", session);
        FolFormula result;
        if (in.annotated()) {
            result = in.statement(null);
        } else {
            result = in.formula();
        }
        in.take(".");
        in.requireEnd();
        signature.addSignature(session.symbols);
        return result;
    }

    @Override
    public FolBeliefSet parseBeliefBase(Reader reader) throws IOException, ParserException {
        Session session = new Session(Paths.get(""));
        new Input(reader, "<input>", session).document(null);
        signature.addSignature(session.symbols);
        return session.result;
    }

    @Override
    public FolBeliefSet parseBeliefBaseFromFile(String filename) throws IOException, ParserException {
        Path file = Paths.get(filename).toRealPath();
        Session session = new Session(file.getParent());
        session.read(file, null);
        signature.addSignature(session.symbols);
        return session.result;
    }

    // Stage symbols for the entire call, including recursively selected statements.
    private final class Session {
        final FolSignature symbols = signature.clone();
        final FolBeliefSet result = new FolBeliefSet();
        final Set<Path> active = new HashSet<>();
        final Path root;

        Session(Path base) {
            root = includeRoot == null ? base : includeRoot;
        }

        void read(Path file, Set<String> selection) throws IOException {
            if (!active.add(file)) throw new ParserException("Cyclic include of " + file);
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                new Input(reader, file.toString(), this).document(selection);
            } finally {
                active.remove(file);
            }
        }
    }

    // Patterns recognize individual tokens only. Comments and quoted strings
    // are scanned separately so that punctuation inside them is never syntax.
    private static final Pattern WORD = Pattern.compile("[$]{0,2}[a-zA-Z][a-zA-Z_0-9]*");
    private static final Pattern NUMBER = Pattern.compile(
        "[+-]?(?:0|[1-9][0-9]*)(?:/[1-9][0-9]*|(?:\\.[0-9]+)?(?:[Ee][+-]?[0-9]+)?)");
    private static final String[] OPERATORS = {"<=>", "<~>", "=>", "<=", "!=", "~&", "~|"};

    private static boolean lower(String s) {
        return !s.isEmpty() && s.charAt(0) >= 'a' && s.charAt(0) <= 'z';
    }

    private static boolean variable(String s) {
        return !s.isEmpty() && s.charAt(0) >= 'A' && s.charAt(0) <= 'Z';
    }

    private static boolean atomicWord(String s) {
        return lower(s) || s.startsWith("'");
    }

    private static String unquote(String s) {
        return s.substring(1, s.length() - 1).replace("\\'", "'").replace("\\\\", "\\");
    }

    // Single quotes around a legal lower word do not change its identity.
    private static String canonical(String s) {
        if (s.startsWith("'")) {
            String value = unquote(s);
            if (lower(value) && WORD.matcher(value).matches()) return value;
        }
        return s;
    }

    private static final class Lexer {
        final String text, source;
        int pos, start;
        String token;

        Lexer(Reader reader, String source) throws IOException {
            this.source = source;
            StringBuilder buffer = new StringBuilder();
            char[] chars = new char[8192];
            int count;
            while ((count = reader.read(chars)) != -1) buffer.append(chars, 0, count);
            text = buffer.toString();
            if (text.startsWith("\uFEFF")) pos++;
            next();
        }

        ParserException error(String message) {
            int line = 1, column = 1;
            for (int i = 0; i < start; i++) {
                char c = text.charAt(i);
                if (c == '\r' || c == '\n') {
                    if (c != '\n' || i == 0 || text.charAt(i - 1) != '\r') line++;
                    column = 1;
                } else column++;
            }
            return new ParserException(source + ":" + line + ":" + column + ": " + message);
        }

        void next() {
            while (pos < text.length()) {
                char c = text.charAt(pos);
                if (Character.isWhitespace(c)) pos++;
                else if (c == '%') {
                    while (pos < text.length() && "\r\n".indexOf(text.charAt(pos)) < 0) pos++;
                } else if (text.startsWith("/*", pos)) {
                    start = pos;
                    int end = text.indexOf("*/", pos + 2);
                    if (end < 0) throw error("Unterminated block comment");
                    pos = end + 2;
                } else break;
            }
            start = pos;
            token = scan();
        }

        String scan() {
            if (pos == text.length()) return "";
            char c = text.charAt(pos);
            if (c == '\'' || c == '"') {
                pos++;
                while (pos < text.length()) {
                    char ch = text.charAt(pos++);
                    if (ch == c) {
                        if (c == '\'' && pos == start + 2) throw error("Empty quoted word");
                        return text.substring(start, pos);
                    }
                    if (ch == '\\') {
                        if (pos == text.length() || (text.charAt(pos) != c && text.charAt(pos) != '\\'))
                            throw error("Invalid quoted escape");
                        pos++;
                    } else if (ch < 32 || ch > 126) throw error("Invalid quoted character");
                }
                throw error("Unterminated quote");
            }
            for (String op : OPERATORS) {
                if (text.startsWith(op, pos)) {
                    pos += op.length();
                    return op;
                }
            }
            if ("()[],.:!?~=&|{}".indexOf(c) >= 0) {
                pos++;
                return String.valueOf(c);
            }
            Matcher m = (c == '+' || c == '-' || Character.isDigit(c) ? NUMBER : WORD)
                .matcher(text).region(pos, text.length());
            if (!m.lookingAt()) throw error("Unexpected character '" + c + "'");
            pos = m.end();
            return m.group();
        }
    }

    // The head is deliberately unresolved until we know if '=' or '!=' follows.
    private static final class Expression {
        final String name;
        final List<Expression> args = new ArrayList<>();
        Expression(String name) { this.name = name; }
    }

    private static final class Binding {
        final String name;
        Variable value;
        Binding(String name) { this.name = name; }
        Variable get(Sort sort) {
            if (value == null) value = new Variable(name, sort == Sort.ANY ? Sort.THING : sort);
            return value;
        }
    }

    private final class Input {
        final Lexer lex;
        final Session session;
        final FolSignature symbols;
        final Map<String, Binding> scope = new HashMap<>();
        final Set<String> used = new HashSet<>();

        Input(Reader reader, String source, Session session) throws IOException {
            lex = new Lexer(reader, source);
            this.session = session;
            symbols = session.symbols;
        }

        boolean is(String s) { return lex.token.equals(s); }
        String pop() {
            String result = lex.token;
            if (result.isEmpty()) throw lex.error("Unexpected end of input");
            lex.next();
            return result;
        }
        boolean take(String s) {
            if (!is(s)) return false;
            pop();
            return true;
        }
        void expect(String s) {
            if (!take(s)) throw lex.error("Expected '" + s + "', found " + display());
        }
        String display() { return is("") ? "end of input" : "'" + lex.token + "'"; }
        void requireEnd() {
            if (!is("")) throw lex.error("Unexpected " + display() + " after formula");
        }

        // A bare predicate named fof is legal. Only treat it as a wrapper
        // when the first two arguments have the name,role, prefix.
        boolean annotated() {
            if (!is("fof")) return false;
            int pos = lex.pos, start = lex.start;
            try {
                pop();
                if (!take("(") || !isName()) return false;
                pop();
                if (!take(",") || !lower(lex.token)) return false;
                pop();
                return is(",");
            } finally {
                lex.pos = pos;
                lex.start = start;
                lex.token = "fof";
            }
        }

        boolean isName() { return atomicWord(lex.token) || lex.token.matches("[+-]?[0-9]+"); }
        String name() {
            if (!isName()) throw lex.error("Expected a formula name");
            return pop();
        }

        void document(Set<String> selected) throws IOException {
            while (!is("")) {
                if (take("include")) {
                    include(selected);
                } else {
                    if (!is("fof")) throw lex.error("Expected fof or include, found " + display());
                    FolFormula f = statement(selected);
                    expect(".");
                    if (f != null) session.result.add(f);
                }
            }
        }

        void include(Set<String> inherited) throws IOException {
            expect("(");
            if (!lex.token.startsWith("'")) throw lex.error("Expected a quoted include path");
            String path = unquote(pop());
            Set<String> selected = inherited;
            if (take(",")) {
                expect("[");
                selected = new HashSet<>();
                do { selected.add(canonical(name())); } while (take(","));
                expect("]");
                if (inherited != null) selected.retainAll(inherited);
            }
            expect(")");
            expect(".");
            if (selected != null && selected.isEmpty()) return;
            Path root = session.root.toRealPath();
            Path file = root.resolve(path).normalize();
            if (!file.startsWith(root))
                throw lex.error("Include outside configured directory: " + path);
            file = file.toRealPath();
            if (!file.startsWith(root))
                throw lex.error("Include outside configured directory: " + path);
            session.read(file, selected);
        }

        FolFormula statement(Set<String> selected) {
            expect("fof");
            expect("(");
            String label = name();
            expect(",");
            if (!lower(lex.token)) throw lex.error("Expected a formula role");
            String role = pop();
            expect(",");
            if (!names.matcher(label).matches() || !roles.matcher(role).matches()
                    || (selected != null && !selected.contains(canonical(label)))) {
                skipFieldList();
                return null;
            }
            used.clear();
            FolFormula result = formula();
            if (take(",")) skipFieldList();
            else expect(")");
            return result;
        }

        // Skip a filtered body or the optional annotations, including the final ')'.
        void skipFieldList() {
            Deque<String> closing = new ArrayDeque<>();
            closing.push(")");
            if (is(")") || is(",")) throw lex.error("Missing field");
            while (!closing.isEmpty()) {
                if (is("")) throw lex.error("Expected " + closing.peek());
                if (take("(")) closing.push(")");
                else if (take("[")) closing.push("]");
                else if (take("{")) closing.push("}");
                else if (is(")") || is("]") || is("}")) expect(closing.pop());
                else if (closing.size() == 1 && take(",")) {
                    if (is(",") || is(")")) throw lex.error("Missing field");
                }
                else if (is(".")) throw lex.error("Unexpected period before closing delimiter");
                else pop();
            }
        }

        // FOF permits homogeneous chains of & or |. Other binary connectives
        // take two unit formulas, so mixing operators requires parentheses.
        FolFormula formula() {
            FolFormula left = unit();
            if (is("&")) {
                Conjunction c = new Conjunction();
                c.add(left);
                while (take("&")) c.add(unit());
                return c;
            }
            if (is("|")) {
                Disjunction d = new Disjunction();
                d.add(left);
                while (take("|")) d.add(unit());
                return d;
            }
            if (take("=>")) return new Implication(left, unit());
            if (take("<=")) return new Implication(unit(), left);
            if (take("<=>")) return new Equivalence(left, unit());
            if (take("<~>")) return new Negation(new Equivalence(left, unit()));
            if (take("~&")) return new Negation(new Conjunction(left, unit()));
            if (take("~|")) return new Negation(new Disjunction(left, unit()));
            return left;
        }

        FolFormula unit() {
            if (take("(")) {
                FolFormula f = formula();
                expect(")");
                return f;
            }
            if (take("~")) return new Negation(unit());
            if (is("!") || is("?")) return quantified();
            if (take("$true")) return new Tautology();
            if (take("$false")) return new Contradiction();
            Expression head = expression();
            try {
                if (is("=") || is("!=")) {
                    Predicate relation = pop().equals("=")
                        ? new EqualityPredicate() : new InequalityPredicate();
                    symbols.add(relation);
                    Term<?> left = term(head, Sort.ANY);
                    Term<?> right = term(expression(), left.getSort());
                    if (!left.getSort().equals(right.getSort()))
                        throw lex.error("Incompatible sorts in equality or inequality");
                    return new FolAtom(relation, left, right);
                }
                if (!atomicWord(head.name)) throw lex.error("Expected a predicate or equality");
                Predicate p = symbols.getPredicate(head.name);
                if (p == null) {
                    p = new Predicate(head.name, head.args.size());
                    symbols.add(p);
                }
                return new FolAtom(p, arguments(head, p.getArgumentTypes()));
            } catch (IllegalArgumentException ex) {
                throw lex.error("Invalid atom " + head.name + ": " + ex.getMessage());
            }
        }

        FolFormula quantified() {
            boolean universal = pop().equals("!");
            expect("[");
            Map<String, Binding> outer = new HashMap<>(scope);
            List<Binding> bindings = new ArrayList<>();
            do {
                if (!variable(lex.token)) throw lex.error("Expected an uppercase variable");
                String original = pop();
                String fresh = original;
                // Tweety forbids rebinding an active variable. Alpha-rename
                // shadowed variables without changing the enclosing scope.
                for (int i = 1; used.contains(fresh); i++) fresh = original + "_" + i;
                used.add(fresh);
                Binding binding = new Binding(fresh);
                bindings.add(binding);
                scope.put(original, binding);
            } while (take(","));
            expect("]");
            expect(":");
            FolFormula body = unit();
            scope.clear();
            scope.putAll(outer);
            Set<Variable> vars = new LinkedHashSet<>();
            for (Binding b : bindings) {
                vars.add(b.get(Sort.THING));
                used.remove(b.name);
            }
            return universal ? new ForallQuantifiedFormula(body, vars)
                             : new ExistsQuantifiedFormula(body, vars);
        }

        Expression expression() {
            if (variable(lex.token)) return new Expression(pop());
            if (!atomicWord(lex.token))
                throw lex.error("Expected a plain FOF symbol or variable, found " + display());
            Expression result = new Expression(canonical(pop()));
            if (take("(")) {
                do { result.args.add(expression()); } while (take(","));
                expect(")");
            }
            return result;
        }

        List<Term<?>> arguments(Expression e, List<Sort> types) {
            if (e.args.size() != types.size())
                throw lex.error(e.name + " expects " + types.size() + " arguments, got " + e.args.size());
            List<Term<?>> result = new ArrayList<>();
            for (int i = 0; i < types.size(); i++)
                result.add(term(e.args.get(i), types.get(i)));
            return result;
        }

        Term<?> term(Expression e, Sort expected) {
            Term<?> result;
            if (variable(e.name)) {
                Binding b = scope.get(e.name);
                if (b == null) throw lex.error("Unbound variable " + e.name);
                result = b.get(expected);
            } else if (e.args.isEmpty()) {
                if (symbols.containsFunctor(e.name))
                    throw lex.error("Missing arguments for function " + e.name);
                Constant c = symbols.getConstant(e.name);
                if (c == null) {
                    c = new Constant(e.name, expected == Sort.ANY ? Sort.THING : expected);
                    symbols.add(c);
                }
                result = c;
            } else {
                if (symbols.containsConstant(e.name))
                    throw lex.error("Constant " + e.name + " cannot take arguments");
                Functor f = symbols.getFunctor(e.name);
                if (f == null) {
                    f = new Functor(e.name, e.args.size());
                    symbols.add(f);
                }
                result = new FunctionalTerm(f, arguments(e, f.getArgumentTypes()));
            }
            if (!expected.equals(result.getSort()))
                throw lex.error("Wrong sort for " + e.name + ", expected " + expected);
            return result;
        }
    }
}

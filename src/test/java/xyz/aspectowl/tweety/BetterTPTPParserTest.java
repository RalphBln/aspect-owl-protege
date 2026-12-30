package xyz.aspectowl.tweety;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import org.tweetyproject.commons.Parser;
import org.tweetyproject.commons.ParserException;
import org.tweetyproject.logics.commons.syntax.Predicate;
import org.tweetyproject.logics.fol.syntax.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import xyz.aspectowl.tptp.tweety.BetterTPTPParser;

import static org.junit.jupiter.api.Assertions.*;

/** Regression tests for the TPTP FOF parser. */
public final class BetterTPTPParserTest {
    private BetterTPTPParser p;
    private FolSignature s;

    @BeforeEach
    void setUp() {
        p = new BetterTPTPParser();
        s = p.getSignature();
    }

    @Test
    void yearIsPredicate() throws Exception {
        Parser<FolBeliefSet, FolFormula> api = p;
        String year = "![C]: ( year(year1900,C) )";
        ForallQuantifiedFormula q = (ForallQuantifiedFormula) api.parseFormula("fof(y,axiom," + year + ").");
        FolAtom a = (FolAtom) q.getFormula();
        assertTrue(a.getPredicate().getName().equals("year") && a.getPredicate().getArity() == 2, year);
        assertTrue(!s.containsFunctor("year") && s.containsPredicate("year"), "year signature");
        assertTrue(a.getArguments().get(0).equals(s.getConstant("year1900")), "constant");
        assertTrue(q.getQuantifierVariables().contains(a.getArguments().get(1)), "bound C");
        assertTrue(q.equals(api.parseFormula(year)), "bare formula");
    }

    @Test
    void nestedTerms() throws Exception {
        assertTrue(p.parseFormula("p(f(a,b), g(h(c,d),e))").isWellFormed(), "nesting");
        assertTrue(s.getPredicate("p").getArity() == 2 && s.getFunctor("g").getArity() == 2, "arity");
        assertTrue(s.getFunctor("h").getArity() == 2 && s.getFunctor("f").getArity() == 2, "inner arity");
    }

    @Test
    void equalityAndInequality() throws Exception {
        assertTrue(((FolAtom)p.parseFormula("f(a,b)=g(c,d)")).getPredicate() instanceof EqualityPredicate, "=");
        assertTrue(((FolAtom)p.parseFormula("a!=b")).getPredicate() instanceof InequalityPredicate, "!=");
        assertTrue(!s.containsPredicate("f") && s.containsConstant("a"), "equality terms");
    }

    @Test
    void quantifierScopes() throws Exception {
        assertTrue(p.parseFormula("![X,Y]: (r(X) => ?[Z]: t(X,Y,Z))").isClosed(), "nested scopes");
        assertTrue(p.parseFormula("![X]: (r(X) & ?[X]: r(X) & r(X))").isClosed(), "shadowing");
    }

    @Test
    void connectives() throws Exception {
        assertTrue(p.parseFormula("u <= v").equals(p.parseFormula("v => u")), "reverse implication");
        assertTrue(p.parseFormula("u ~& v").equals(p.parseFormula("~(u & v)")), "nand");
        assertTrue(p.parseFormula("u ~| v").equals(p.parseFormula("~(u | v)")), "nor");
        assertTrue(p.parseFormula("u <~> v").equals(p.parseFormula("~(u <=> v)")), "xor");
        assertInstanceOf(Disjunction.class, p.parseFormula("$true | $false | ~u"));
    }

    @Test
    void quotedSymbols() throws Exception {
        assertTrue(p.parseFormula("'u'").equals(p.parseFormula("u")), "quoted word");
        assertTrue(p.parseFormula("'a.*b'('a,).%x','a\\'b')").isWellFormed(), "quoted punctuation");
    }

    @Test
    void annotationsAndComments() throws Exception {
        assertTrue(p.parseBeliefBase("/* x */ fof('a,b', axiom,\n u, file('q.p',x),[foo(1.2)])."
                + " fof(v1, hypothesis, v). % end").size() == 2, "annotation and comments");
    }

    @Test
    void formulaFilters() throws Exception {
        p.setFormulaNames("keep");
        assertTrue(p.parseBeliefBase("fof(other,axiom,ignored). fof(keep,axiom,u).").size() == 1, "names");
        assertTrue(!s.containsPredicate("ignored"), "filtered signature");
        p.resetFormulaNames();
        p.setFormulaRoles("lemma");
        assertNull(p.parseFormula("fof(x,axiom,u)."), "roles");
        p.resetFormulaRoles();
    }

    @ParameterizedTest(name = "rejects [{index}] {0}")
    @ValueSource(strings = {"p(a)", "p(a,b,c)", "p(a,f(b))", "r(X)", "![X]:r(X) & r(X)",
                "u & v | w", "u => v => w", "p()", "p(a,)", "u v", "fof(x,axiom,u",
                "![x]:u", "u /*", "'oops", "newpred(k) &", "a=b=c", "fof(x,axiom,u). v", "fof(x,axiom,u,source,).",
                "fof(x,axiom,u,source([x)).", "![X]:p(X,X) & r(X)", "p(f(a,b),g(a,b,c))"})
    void rejectsInvalidFormula(String input) throws Exception {
        // Recreate the signature on which the original rejection checks depended.
        p.parseFormula("p(f(a,b), g(h(c,d),e))");
        p.parseFormula("![X,Y]: (r(X) => ?[Z]: t(X,Y,Z))");
        ParserException ex = assertThrows(ParserException.class, () -> p.parseFormula(input));
        assertTrue(ex.getMessage().contains(":"), input);
        assertFalse(s.containsPredicate("newpred"));
        assertFalse(s.containsConstant("k"));
    }

    @Test
    void rollsBackInvalidDocument() throws Exception {
        assertThrows(ParserException.class, () ->
                p.parseBeliefBase("fof(x,axiom,staged). fof(y,axiom,r())."));
        assertFalse(s.containsPredicate("staged"));
    }

    @Test
    void preservesProvidedSignature() throws Exception {
        FolSignature provided = new FolSignature();
        Predicate pred = new Predicate("known", 1);
        provided.add(pred);
        p.setSignature(provided);
        assertSame(pred, ((FolAtom)p.parseFormula("known(arg)")).getPredicate());
        assertTrue(provided.containsConstant("arg"));
    }

    @Test
    void selectsIncludedFormulas(@TempDir Path dir) throws Exception {
        Path child = dir.resolve("child.p"), parent = dir.resolve("parent.p");
        Files.writeString(child, "fof('one.x',axiom,ok). fof(two,axiom,omit).", StandardCharsets.UTF_8);
        Files.writeString(parent, "include('child.p',['one.x']). fof(m,axiom,local).", StandardCharsets.UTF_8);
        assertEquals(2, p.parseBeliefBaseFromFile(parent.toString()).size());
        assertFalse(s.containsPredicate("omit"));
    }

    @Test
    void rejectsEscapingInclude(@TempDir Path dir) throws Exception {
        p.setIncludePath(dir.toString());
        ParserException ex = assertThrows(ParserException.class, () ->
                p.parseBeliefBase("include('../outside.p')."));
        assertTrue(ex.getMessage().contains("outside configured"));
    }

    @Test
    void rejectsCyclicIncludes(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("parent.p"), "include('child.p').", StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("child.p"), "include('parent.p').", StandardCharsets.UTF_8);
        p.setIncludePath(dir.toString());
        ParserException ex = assertThrows(ParserException.class, () ->
                p.parseBeliefBase("include('parent.p')."));
        assertTrue(ex.getMessage().contains("Cyclic"));
    }
}

package xyz.aspectowl.protege.editor.core.ui.renderer;

import org.junit.jupiter.api.Test;
import org.protege.editor.owl.ui.renderer.OWLClassIcon;
import org.semanticweb.owlapi.model.*;
import xyz.aspectowl.owlapi.model.impl.AspectOWLOntologyManagerImpl;

import javax.swing.ImageIcon;
import java.awt.Color;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AspectOWLIconProviderTest {
    private static final Color TURQUOISE = new Color(31, 182, 170);
    private final AspectOWLOntologyManagerImpl manager = new AspectOWLOntologyManagerImpl();
    private final OWLDataFactory df = manager.getOWLDataFactory();
    private final ImageIcon fallback = new ImageIcon();
    private final AspectOWLIconProviderImpl icons = new AspectOWLIconProviderImpl(o -> fallback, cls -> false);

    private OWLClass cls(String name) {
        return df.getOWLClass(IRI.create("http://aspectowl.xyz/example/deeply-nested/" + name));
    }

    private OWLClassIcon icon(String name) {
        return assertInstanceOf(OWLClassIcon.class, icons.getIcon(cls(name)));
    }

    @Test
    void colorsNestedAdviceAndRestrictionFillersButExcludesTheTarget() throws Exception {
        OWLOntology ontology;
        try (var in = getClass().getResourceAsStream("/syntax/deeply-nested.aofn")) {
            ontology = manager.loadOntologyFromOntologyDocument(in);
        }
        icons.refresh(Set.of(ontology));
        assertEquals(OWLClassIcon.COLOR, icon("A").getEntityColor());
        assertEquals(OWLClassIcon.COLOR, icon("B").getEntityColor());
        for (String name : Set.of("C", "D", "E", "F", "G", "H")) {
            assertEquals(TURQUOISE, icon(name).getEntityColor(), name);
        }
        assertSame(fallback, icons.getIcon(df.getOWLObjectProperty(IRI.create("urn:test#r"))));
    }

    @Test
    void retainedIconsFollowTheLastVisibleUseOfEachClass() throws Exception {
        var first = manager.createOntology();
        var second = manager.createOntology();
        var target = df.getOWLSubClassOfAxiom(cls("B"), cls("A"));
        var aspects = manager.getAspectManager();
        var direct = aspects.assertion(target, cls("C"));
        var complex = aspects.assertion(target, df.getOWLObjectIntersectionOf(cls("C"),
                df.getOWLObjectComplementOf(cls("D"))));
        manager.addAxioms(first, Set.of(target, direct));
        manager.addAxioms(second, Set.of(target, complex));
        var c = icon("C");
        var d = icon("D");
        icons.refresh(Set.of(first, second));
        assertEquals(TURQUOISE, c.getEntityColor());
        assertEquals(TURQUOISE, d.getEntityColor());
        manager.removeAxiom(first, direct);
        icons.refresh(Set.of(first, second));
        assertEquals(TURQUOISE, c.getEntityColor());
        manager.applyChanges(aspects.editChanges(second, complex, cls("D")));
        icons.refresh(Set.of(first, second));
        assertEquals(OWLClassIcon.COLOR, c.getEntityColor());
        assertEquals(TURQUOISE, d.getEntityColor());
        icons.refresh(Set.of(first));
        assertEquals(OWLClassIcon.COLOR, d.getEntityColor());
    }
}

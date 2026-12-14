package xyz.aspectowl.protege.editorkit;

import org.junit.jupiter.api.Test;
import org.protege.editor.core.editorkit.EditorKitFactory;
import org.semanticweb.owlapi.formats.FunctionalSyntaxDocumentFormat;
import org.semanticweb.owlapi.model.*;
import xyz.aspectowl.owlapi.model.OWLAspectAssertionAxiom;
import xyz.aspectowl.owlapi.model.impl.AspectOWLOntologyManagerImpl;
import xyz.aspectowl.parser.AspectOWLFunctionalSyntaxDocumentFormat;

import java.net.URI;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AspectEditorKitTest {
    @Test
    void factorySupportsAspectAndRegularDocuments() {
        EditorKitFactory factory = new AspectOWLEditorKitFactory();
        assertTrue(factory.canLoad(URI.create("file:/tmp/example.aofn")));
        assertTrue(factory.canLoad(URI.create("https://example.org/o.AOFN?version=1")));
        assertTrue(factory.canLoad(URI.create("file:/tmp/example.owl")));
        assertFalse(factory.canLoad(URI.create("file:/tmp/example.aofn.txt")));
        var syntax = new AspectOWLFunctionalSyntaxDocumentFormat();
        assertTrue(AspectOntologyFormats.supportsAspects(syntax));
        assertEquals(Set.of(".aofn"), AspectOntologyFormats.extensions(syntax));
        assertFalse(AspectOntologyFormats.supportsAspects(new FunctionalSyntaxDocumentFormat()));
    }

    @Test
    void frameEditAndDeleteIncludeNestedAssertions() throws Exception {
        var manager = new AspectOWLOntologyManagerImpl();
        var ontology = manager.createOntology();
        var aspects = manager.getAspectManager();
        var df = manager.getOWLDataFactory();
        var a = df.getOWLClass(IRI.create("urn:test#A"));
        var b = df.getOWLClass(IRI.create("urn:test#B"));
        var original = df.getOWLSubClassOfAxiom(a, b);
        var parent = aspects.assertion(original, a);
        var child = aspects.assertion(parent, b);
        manager.addAxioms(ontology, Set.of(original, parent, child));

        var edited = df.getOWLSubClassOfAxiom(b, a);
        manager.applyChanges(AspectOWLModelManagerImpl.withAspects(aspects,
                List.of(new RemoveAxiom(ontology, original), new AddAxiom(ontology, edited))));
        var revised = aspects.assertion(edited, a);
        assertEquals(Set.of(edited, revised, aspects.assertion(revised, b)), ontology.getAxioms());

        manager.applyChanges(AspectOWLModelManagerImpl.withAspects(aspects, List.of(new RemoveAxiom(ontology, edited))));
        assertTrue(ontology.isEmpty());
    }

    @Test
    void reloadReplacesNestedAssertionsWithoutChangingTheActiveOntologyObject() throws Exception {
        var manager = new AspectOWLOntologyManagerImpl();
        var current = manager.createOntology();
        OWLOntology fresh;
        try (var in = getClass().getResourceAsStream("/syntax/deeply-nested.aofn")) {
            fresh = new AspectOWLOntologyManagerImpl().loadOntologyFromOntologyDocument(in);
        }
        var target = fresh.getAxioms(AxiomType.SUBCLASS_OF).iterator().next();
        var previous = manager.getAspectManager().assertion(target, manager.getOWLDataFactory().getOWLThing());
        manager.addAxioms(current, Set.of(target, previous));
        manager.applyChanges(AspectOntologyIO.diff(current, fresh));
        assertEquals(fresh.getOntologyID(), current.getOntologyID());
        assertEquals(fresh.getAxioms(), current.getAxioms());
        assertEquals(6, current.getAxiomCount(OWLAspectAssertionAxiom.TYPE));
        assertTrue(AspectOntologyIO.diff(current, fresh).isEmpty());
    }
}

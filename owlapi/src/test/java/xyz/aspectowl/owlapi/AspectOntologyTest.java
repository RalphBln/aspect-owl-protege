package xyz.aspectowl.owlapi;

import org.junit.jupiter.api.Test;
import org.semanticweb.owlapi.io.StringDocumentSource;
import org.semanticweb.owlapi.io.StringDocumentTarget;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.model.parameters.Imports;
import org.semanticweb.owlapi.util.OWLEntityRenamer;
import org.semanticweb.owlapi.util.OWLAxiomVisitorExAdapter;
import xyz.aspectowl.owlapi.model.*;
import xyz.aspectowl.owlapi.model.impl.AspectOWLOntologyManagerImpl;
import xyz.aspectowl.owlapi.visitor.AspectOWLAxiomVisitorAdapterEx;
import xyz.aspectowl.parser.AspectOWLFunctionalSyntaxDocumentFormat;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AspectOntologyTest {
    private final AspectOWLOntologyManagerImpl manager = new AspectOWLOntologyManagerImpl();
    private final OWLAspectManager aspects = manager.getAspectManager();
    private final OWLDataFactory df = manager.getOWLDataFactory();
    private final OWLClass a = cls("A");
    private final OWLClass b = cls("B");
    private final OWLAxiom target = df.getOWLSubClassOfAxiom(a, b);

    private OWLClass cls(String name) {
        return df.getOWLClass(IRI.create("urn:test#" + name));
    }

    private OWLAspectAssertionAxiom only(OWLOntology ontology, OWLAxiom root) {
        var assertions = aspects.getAspectAssertionAxioms(ontology, root);
        assertEquals(1, assertions.size());
        return assertions.iterator().next();
    }

    @Test
    void nestedFunctionalSyntaxRoundTrip() throws Exception {
        OWLOntology ontology;
        try (var in = getClass().getResourceAsStream("/deeply-nested.aofn")) {
            ontology = manager.loadOntologyFromOntologyDocument(in);
        }
        var document = new StringDocumentTarget();
        manager.saveOntology(ontology, new AspectOWLFunctionalSyntaxDocumentFormat(), document);
        var reloaded = new AspectOWLOntologyManagerImpl()
                .loadOntologyFromOntologyDocument(new StringDocumentSource(document.toString()));
        assertEquals(6, ontology.getAxiomCount(OWLAspectAssertionAxiom.TYPE));
        assertEquals(ontology.getAxioms(OWLAspectAssertionAxiom.TYPE), reloaded.getAxioms(OWLAspectAssertionAxiom.TYPE));
        OWLAxiom current = reloaded.getAxioms(AxiomType.SUBCLASS_OF).iterator().next();
        for (int i = 0; i < 6; i++) {
            var next = only(reloaded, current);
            assertEquals(i == 2, next.getAspect().isAnonymous());
            current = next;
        }
        assertFalse(aspects.hasAssertedAspects(reloaded, current));
    }

    @Test
    void nestedEditAndDeleteAreOntologyChanges() throws Exception {
        var ontology = manager.createOntology();
        var parent = aspects.assertion(target, cls("C"));
        var child = aspects.assertion(parent, df.getOWLObjectComplementOf(a));
        var leaf = aspects.assertion(child, cls("D"));
        manager.addAxioms(ontology, Set.of(target, parent, child, leaf));
        assertEquals(4, ontology.getLogicalAxiomCount());
        assertTrue(ontology.getLogicalAxioms().contains(leaf));
        assertEquals(3, ontology.getAxiomCount(OWLAspectAssertionAxiom.TYPE));
        assertFalse(AxiomType.AXIOM_TYPES.contains(OWLAspectAssertionAxiom.TYPE));
        assertNotEquals(AxiomType.DATATYPE_DEFINITION.getIndex(), parent.getAxiomType().getIndex());
        manager.applyChanges(aspects.editChanges(ontology, parent, cls("Revised")));
        var edited = only(ontology, target);
        assertEquals(cls("Revised"), edited.getAspect().asClassExpression());
        var nested = only(ontology, edited);
        assertEquals(child.getAspect(), nested.getAspect());
        assertEquals(leaf.getAspect(), only(ontology, nested).getAspect());
        assertFalse(ontology.containsAxiom(leaf));
        manager.applyChanges(aspects.deleteChanges(ontology, edited));
        assertEquals(Set.of(target), ontology.getAxioms());
        assertFalse(aspects.hasAspects(ontology));
    }

    @Test
    void nestedAssertionsOnPropertyIndividualAndAnnotationAxioms() throws Exception {
        var ontology = manager.createOntology();
        var objectProperty = df.getOWLObjectProperty(IRI.create("urn:test#r"));
        var dataProperty = df.getOWLDataProperty(IRI.create("urn:test#p"));
        var individual = df.getOWLNamedIndividual(IRI.create("urn:test#x"));
        Set<OWLAxiom> targets = Set.of(df.getOWLFunctionalObjectPropertyAxiom(objectProperty),
                df.getOWLFunctionalDataPropertyAxiom(dataProperty),
                df.getOWLClassAssertionAxiom(a, individual),
                df.getOWLAnnotationAssertionAxiom(df.getRDFSLabel(), a.getIRI(), df.getOWLLiteral("A")));
        for (var base : targets) {
            var parent = aspects.assertion(base, df.getOWLObjectSomeValuesFrom(objectProperty, a));
            var child = aspects.assertion(parent, b);
            manager.addAxioms(ontology, Set.of(base, parent, child));
            assertEquals(child, only(ontology, only(ontology, base)));
        }
        assertEquals(2 * targets.size(), ontology.getAxiomCount(OWLAspectAssertionAxiom.TYPE));
        for (var base : targets) {
            manager.applyChanges(aspects.deleteChanges(ontology, only(ontology, base)));
        }
        assertEquals(targets, ontology.getAxioms());
    }

    @Test
    void editingAnAnnotatedVariantKeepsSharedDescendants() throws Exception {
        var ontology = manager.createOntology();
        var parent = aspects.assertion(target, cls("C"));
        var label = df.getOWLAnnotation(df.getRDFSLabel(), df.getOWLLiteral("source"));
        var variant = (OWLAspectAssertionAxiom) parent.getAnnotatedAxiom(Set.of(label));
        var child = aspects.assertion(parent, cls("D"));
        var leaf = aspects.assertion(child, cls("E"));
        manager.addAxioms(ontology, Set.of(target, parent, variant, child, leaf));
        manager.applyChanges(aspects.editChanges(ontology, variant, cls("Revised")));
        var revised = aspects.assertion(target, cls("Revised"));
        assertTrue(ontology.containsAxiom(revised.getAnnotatedAxiom(Set.of(label))));
        assertEquals(leaf, only(ontology, only(ontology, parent)));
        assertEquals(leaf.getAspect(), only(ontology, only(ontology, revised)).getAspect());
        manager.applyChanges(aspects.deleteChanges(ontology, parent));
        assertFalse(ontology.containsAxiom(leaf));
        assertEquals(leaf.getAspect(), only(ontology, only(ontology, revised)).getAspect());
    }

    @Test
    void referencesAndRenamesIncludeAdviceAndPointcut() throws Exception {
        var ontology = manager.createOntology();
        var aspect = aspects.assertion(target, df.getOWLObjectComplementOf(cls("C")));
        manager.addAxioms(ontology, Set.of(target, aspect));
        assertEquals(Set.of(a, b, cls("C")), aspect.getSignature());
        assertTrue(aspect.getNestedClassExpressions().contains(cls("C")));
        assertTrue(ontology.getReferencingAxioms(cls("C")).contains(aspect));
        var renamer = new OWLEntityRenamer(manager, Set.of(ontology));
        manager.applyChanges(renamer.changeIRI(cls("C"), cls("D").getIRI()));
        manager.applyChanges(renamer.changeIRI(a, cls("E").getIRI()));
        var edited = only(ontology, df.getOWLSubClassOfAxiom(cls("E"), b));
        assertEquals(df.getOWLObjectComplementOf(cls("D")), edited.getAspect().asClassExpression());
        assertTrue(ontology.getReferencingAxioms(cls("C")).isEmpty());
    }

    @Test
    void dispatchesCustomAndStandardVisitors() throws Exception {
        var ontology = manager.createOntology();
        var assertion = aspects.assertion(target, a);
        manager.addAxioms(ontology, Set.of(target, assertion));
        var oriented = assertInstanceOf(AspectOrientedOWLOntology.class, ontology);
        assertEquals(Set.of(assertion.getAspect()), oriented.getAspects());
        var visitor = new AspectOWLAxiomVisitorAdapterEx<>("ordinary") {
            @Override public String visit(OWLAspectAssertionAxiom axiom) {
                return "aspect";
            }
        };
        assertEquals("ordinary", target.accept(visitor));
        assertEquals("aspect", assertion.accept(visitor));
        assertEquals("default", assertion.accept(new OWLAxiomVisitorExAdapter<>("default")));
    }

    @Test
    void annotationAndImportScope() throws Exception {
        var ontology = manager.createOntology(IRI.create("urn:first"));
        var other = manager.createOntology(IRI.create("urn:other"));
        var label = df.getOWLAnnotation(df.getRDFSLabel(), df.getOWLLiteral("source"));
        var aspect = aspects.assertion(target, cls("C"));
        var annotated = (OWLAspectAssertionAxiom) aspect.getAnnotatedAxiom(Set.of(label));
        manager.addAxioms(ontology, Set.of(target, annotated));
        assertEquals(Set.of(label), annotated.getAnnotations());
        assertEquals(aspect, annotated.getAxiomWithoutAnnotations());
        assertEquals(annotated, only(ontology, target.getAnnotatedAxiom(Set.of(label))));
        assertTrue(aspects.getAspectAssertionAxioms(other, aspect.getAspect(), Imports.INCLUDED).isEmpty());
        manager.applyChange(new AddImport(other, df.getOWLImportsDeclaration(IRI.create("urn:first"))));
        assertEquals(2, other.getLogicalAxiomCount(Imports.INCLUDED));
        assertEquals(0, other.getLogicalAxiomCount(Imports.EXCLUDED));
        assertTrue(other.getLogicalAxioms(Imports.INCLUDED).contains(annotated));
        assertEquals(Set.of(annotated), aspects.getAspectAssertionAxioms(other, aspect.getAspect(), Imports.INCLUDED));
        assertTrue(aspects.getAspectAssertionAxioms(other, aspect.getAspect(), Imports.EXCLUDED).isEmpty());
        manager.applyChange(new SetOntologyID(ontology, IRI.create("urn:new")));
        assertEquals(annotated, only(ontology, target));
    }
}

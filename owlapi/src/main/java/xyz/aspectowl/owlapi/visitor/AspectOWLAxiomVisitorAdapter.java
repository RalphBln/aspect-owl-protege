package xyz.aspectowl.owlapi.visitor;

import org.semanticweb.owlapi.util.OWLAxiomVisitorAdapter;
import xyz.aspectowl.owlapi.model.AspectOWLAxiomVisitor;
import xyz.aspectowl.owlapi.model.OWLAspectAssertionAxiom;

public class AspectOWLAxiomVisitorAdapter extends OWLAxiomVisitorAdapter implements AspectOWLAxiomVisitor {
    @Override
    public void visit(OWLAspectAssertionAxiom axiom) {
        handleDefault(axiom);
    }
}

package xyz.aspectowl.owlapi.visitor;

import org.semanticweb.owlapi.util.OWLAxiomVisitorExAdapter;
import xyz.aspectowl.owlapi.model.AspectOWLAxiomVisitorEx;
import xyz.aspectowl.owlapi.model.OWLAspectAssertionAxiom;

public class AspectOWLAxiomVisitorAdapterEx<T> extends OWLAxiomVisitorExAdapter<T>
        implements AspectOWLAxiomVisitorEx<T> {
    public AspectOWLAxiomVisitorAdapterEx() {
        this(null);
    }

    public AspectOWLAxiomVisitorAdapterEx(T defaultValue) {
        super(defaultValue);
    }

    @Override
    public T visit(OWLAspectAssertionAxiom axiom) {
        return doDefault(axiom);
    }
}

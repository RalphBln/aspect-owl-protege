package xyz.aspectowl.owlapi.visitor;

import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.util.OWLClassExpressionCollector;
import xyz.aspectowl.owlapi.model.*;

import java.util.HashSet;
import java.util.Set;

public class AspectOWLClassExpressionCollector extends OWLClassExpressionCollector
        implements AspectOWLAxiomVisitorEx<Set<OWLClassExpression>> {
    private final OWLClassExpressionCollector delegate;

    public AspectOWLClassExpressionCollector(OWLClassExpressionCollector delegate) {
        this.delegate = delegate;
    }

    @Override
    public Set<OWLClassExpression> visit(OWLAspectAssertionAxiom axiom) {
        var result = new HashSet<>(axiom.getAspect().asClassExpression().accept(delegate));
        if (axiom.getPointcut() instanceof AspectOWLAxiomPointcut pointcut) {
            pointcut.getAssertedAxiomsInPointcut().forEach(target -> result.addAll(target.accept(delegate)));
        }
        return result;
    }
}

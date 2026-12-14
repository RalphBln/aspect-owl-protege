package xyz.aspectowl.owlapi.model.impl;

import java.util.Set;
import org.semanticweb.owlapi.model.*;
import uk.ac.manchester.cs.owl.owlapi.OWLDataFactoryImpl;
import xyz.aspectowl.owlapi.model.*;

public class AspectOWLDataFactoryImpl extends OWLDataFactoryImpl {
    public OWLAspect getAspect(OWLClassExpression expression, Set<OWLAnnotation> annotations) {
        return createAspect(expression, annotations);
    }

    static OWLAspect createAspect(OWLClassExpression expression, Set<OWLAnnotation> annotations) {
        if (expression instanceof OWLAspect aspect) {
            expression = aspect.asClassExpression();
        }
        if (expression.isAnonymous()) {
            return new OWLAnonymousAspectImpl((OWLAnonymousClassExpression) expression, annotations);
        }
        return new OWLNamedAspectImpl(expression.asOWLClass().getIRI(), annotations);
    }

    public OWLAspectAssertionAxiom getAspectAssertionAxiom(AspectOWLPointcut<?> pointcut, OWLAspect aspect) {
        return new OWLAspectAssertionAxiomImpl(pointcut, aspect);
    }
}

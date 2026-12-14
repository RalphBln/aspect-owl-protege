package xyz.aspectowl.owlapi.model;

import org.semanticweb.owlapi.model.OWLLogicalAxiom;
import org.semanticweb.owlapi.model.AxiomType;
import xyz.aspectowl.owlapi.model.impl.AspectAxiomType;

public interface OWLAspectAssertionAxiom extends OWLLogicalAxiom {
    AxiomType<OWLAspectAssertionAxiom> TYPE = AspectAxiomType.ASPECT_ASSERTION;

    OWLAspect getAspect();
    AspectOWLPointcut<?> getPointcut();
}

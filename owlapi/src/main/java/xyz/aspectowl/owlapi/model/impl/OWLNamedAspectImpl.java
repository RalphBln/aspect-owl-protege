package xyz.aspectowl.owlapi.model.impl;

import xyz.aspectowl.owlapi.model.OWLAspectVisitor;
import xyz.aspectowl.owlapi.model.OWLAspect;
import xyz.aspectowl.owlapi.model.OWLNamedAspect;
import org.semanticweb.owlapi.model.*;
import uk.ac.manchester.cs.owl.owlapi.OWLClassImpl;

import javax.annotation.Nonnull;
import java.util.Collections;

import java.util.Set;

public class OWLNamedAspectImpl extends OWLClassImpl implements OWLNamedAspect {

    private final Set<OWLAnnotation> annotations;
    
    /**
     * @param iri class iri
     * @param annotations
     */
    public OWLNamedAspectImpl(@Nonnull IRI iri, Set<OWLAnnotation> annotations) {
        super(iri);
        this.annotations = Set.copyOf(annotations);
    }

    @Override
    public void accept(OWLObjectVisitor visitor) {
        if (visitor instanceof OWLAspectVisitor v) {
            v.visit((OWLAspect) this);
        } else {
            super.accept(visitor);
        }
    }

    @Override
    public Set<OWLObjectProperty> getAccessibilityRelations() {
        return getObjectPropertiesInSignature();
    }

    @Override
    public OWLAspect getAspectWithoutAnnotations() {
        return new OWLNamedAspectImpl(getIRI(), Collections.emptySet());
    }

    @Nonnull
    @Override
    public Set<OWLAnnotation> getAnnotations() {
        return annotations;
    }
    
    @Override
    public OWLClassExpression asClassExpression() {
        return new OWLClassImpl(getIRI());
    }
}

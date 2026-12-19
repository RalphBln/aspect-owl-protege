package xyz.aspectowl.owlapi.model.impl;

import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.util.*;
import uk.ac.manchester.cs.owl.owlapi.AbstractEntityRegistrationManager;
import uk.ac.manchester.cs.owl.owlapi.OWLLogicalAxiomImplWithEntityAndAnonCaching;
import xyz.aspectowl.owlapi.model.*;
import xyz.aspectowl.owlapi.visitor.AspectOWLClassExpressionCollector;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Structural axiom. Like other OWL axioms, it can belong to multiple ontologies. */
public final class OWLAspectAssertionAxiomImpl extends OWLLogicalAxiomImplWithEntityAndAnonCaching
        implements OWLAspectAssertionAxiom {
    private final AspectOWLPointcut<?> pointcut;
    private final OWLAspect aspect;

    public OWLAspectAssertionAxiomImpl(AspectOWLPointcut<?> pointcut, OWLAspect aspect) {
        super(aspect.getAnnotations());
        this.pointcut = Objects.requireNonNull(pointcut);
        this.aspect = aspect;
    }

    @Override
    public OWLAspect getAspect() {
        return aspect;
    }

    @Override
    public AspectOWLPointcut<?> getPointcut() {
        return pointcut;
    }

    @Override
    public void accept(OWLAxiomVisitor visitor) {
        if (visitor instanceof AspectOWLAxiomVisitor v) {
            v.visit(this);
        } else if (visitor instanceof AbstractEntityRegistrationManager index) {
            // Both the signature collector and the add/remove reference indexes
            // walk the constituents. Never register the join point as a second axiom.
            if (pointcut instanceof AspectOWLJoinPointAxiomPointcut join) {
                join.getJoinPointAxiom().accept(index);
            } else if (pointcut instanceof AspectOWLEntityPointcut entity) {
                entity.getJoinPointEntity().getSubject().accept(index);
            }
            aspect.asClassExpression().accept(index);
            getAnnotations().forEach(a -> a.accept(index));
        } else if (visitor instanceof OWLObjectDuplicator duplicator) {
            duplicate(duplicator);
        }
        // Ordinary axiom visitors (including OWL format writers) have no
        // representation for an aspect assertion and skip it.
    }

    @Override
    @SuppressWarnings("unchecked")
    public <O> O accept(OWLAxiomVisitorEx<O> visitor) {
        if (visitor instanceof AspectOWLAxiomVisitorEx<O> v) {
            return v.visit(this);
        }
        if (visitor instanceof OWLClassExpressionCollector collector) {
            return (O) new AspectOWLClassExpressionCollector(collector).visit(this);
        }
        if (visitor instanceof OWLEntityCollector collector) {
            if (pointcut instanceof AspectOWLJoinPointAxiomPointcut join) {
                join.getJoinPointAxiom().accept(collector);
            }
            getAnnotations().forEach(a -> a.accept(collector));
            return (O) aspect.asClassExpression().accept(collector);
        }
        if (visitor instanceof NNF) {
            return (O) getNNF();
        }
        if (visitor instanceof OWLBaseVisitorExAdapter<?, ?> adapter) {
            return (O) OWLAPIVisitorSupport.defaultValue(adapter, this);
        }
        return null;
    }

    private void duplicate(OWLObjectDuplicator visitor) {
        AspectOWLPointcut<?> copy = pointcut;
        if (pointcut instanceof AspectOWLJoinPointAxiomPointcut join) {
            copy = new AspectOWLJoinPointAxiomPointcut(visitor.duplicateObject(join.getJoinPointAxiom()));
        } else if (pointcut instanceof AspectOWLEntityPointcut entity) {
            copy = new AspectOWLEntityPointcut(new OWLJoinPoint(
                    visitor.duplicateObject(entity.getJoinPointEntity().getSubject())));
        }
        Set<OWLAnnotation> annotations = getAnnotations().stream()
                .<OWLAnnotation>map(a -> visitor.duplicateObject(a)).collect(Collectors.toSet());
        OWLClassExpression expression = visitor.duplicateObject(aspect.asClassExpression());
        OWLAPIVisitorSupport.setResult(visitor, new OWLAspectAssertionAxiomImpl(copy,
                AspectOWLDataFactoryImpl.createAspect(expression, annotations)));
    }

    @Override
    public void accept(OWLObjectVisitor visitor) {
        accept((OWLAxiomVisitor) visitor);
    }

    @Override
    public <O> O accept(OWLObjectVisitorEx<O> visitor) {
        return accept((OWLAxiomVisitorEx<O>) visitor);
    }

    @Override
    public OWLAspectAssertionAxiom getAxiomWithoutAnnotations() {
        return isAnnotated() ? new OWLAspectAssertionAxiomImpl(pointcut, aspect.getAspectWithoutAnnotations()) : this;
    }

    @Override
    public OWLAspectAssertionAxiom getAnnotatedAxiom(Set<OWLAnnotation> annotations) {
        return new OWLAspectAssertionAxiomImpl(pointcut,
                AspectOWLDataFactoryImpl.createAspect(aspect.asClassExpression(), mergeAnnos(annotations)));
    }

    @Override
    public OWLAxiom getNNF() {
        return new OWLAspectAssertionAxiomImpl(pointcut,
                AspectOWLDataFactoryImpl.createAspect(aspect.asClassExpression().getNNF(), getAnnotations()));
    }

    @Override
    public AxiomType<OWLAspectAssertionAxiom> getAxiomType() {
        return TYPE;
    }

    @Override
    protected int compareObjectOfSameType(OWLObject object) {
        OWLAspectAssertionAxiom other = (OWLAspectAssertionAxiom) object;
        int diff = pointcut.compareTo(other.getPointcut());
        return diff == 0 ? aspect.asClassExpression().compareTo(other.getAspect().asClassExpression()) : diff;
    }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof OWLAspectAssertionAxiom other && super.equals(other)
                && pointcut.equals(other.getPointcut()) && aspect.equals(other.getAspect());
    }

    @Override
    public int hashCode() {
        return Objects.hash(pointcut, aspect, getAnnotations());
    }

    @Override
    public String toString() {
        return String.format("Aspect(%s %s)", pointcut, aspect);
    }
}

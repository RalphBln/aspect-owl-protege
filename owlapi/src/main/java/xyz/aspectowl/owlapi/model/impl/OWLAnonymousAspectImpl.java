package xyz.aspectowl.owlapi.model.impl;

import xyz.aspectowl.owlapi.model.OWLAnonymousAspect;
import xyz.aspectowl.owlapi.model.OWLAspect;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.util.OWLObjectTypeIndexProvider;
import uk.ac.manchester.cs.owl.owlapi.OWLAnonymousClassExpressionImpl;

import javax.annotation.Nonnull;
import java.util.Objects;
import java.util.Set;
import xyz.aspectowl.owlapi.model.OWLAspectVisitor;

public class OWLAnonymousAspectImpl extends OWLAnonymousClassExpressionImpl implements OWLAnonymousAspect {
    private final OWLAnonymousClassExpression ceDelegate;
    private final Set<OWLAnnotation> annotations;

    public OWLAnonymousAspectImpl(OWLAnonymousClassExpression expression, Set<OWLAnnotation> annotations) {
        this.ceDelegate = Objects.requireNonNull(expression);
        this.annotations = Set.copyOf(annotations);
    }

    @Override
    public OWLClassExpression getClassExpression() {
        return ceDelegate;
    }

    @Override
    public Set<OWLObjectProperty> getAccessibilityRelations() {
        return ceDelegate.getObjectPropertiesInSignature();
    }

    @Override
    public OWLAspect getAspectWithoutAnnotations() {
        return new OWLAnonymousAspectImpl(ceDelegate, Set.of());
    }

    @Override
    public OWLClassExpression asClassExpression() {
        return ceDelegate;
    }

    @Nonnull
    @Override
    public ClassExpressionType getClassExpressionType() {
        return ceDelegate.getClassExpressionType();
    }

    @Override
    public boolean isClassExpressionLiteral() {
        return ceDelegate.isClassExpressionLiteral();
    }

    @Override
    public void accept(@Nonnull OWLClassExpressionVisitor visitor) {
        ceDelegate.accept(visitor);
    }

    @Nonnull
    @Override
    public <O> O accept(@Nonnull OWLClassExpressionVisitorEx<O> visitor) {
        return ceDelegate.accept(visitor);
    }

    @Override
    protected int index() {
        // A wrapper is not itself a restriction or a Boolean operator.
        return OWLObjectTypeIndexProvider.CLASS_EXPRESSION_TYPE_INDEX_BASE + 100;
    }

    @Override
    protected int compareObjectOfSameType(@Nonnull OWLObject object) {
        return ceDelegate.compareTo(((OWLAnonymousAspect) object).getClassExpression());
    }

    @Override
    public void accept(@Nonnull OWLObjectVisitor visitor) {
        if (visitor instanceof OWLAspectVisitor v) {
            v.visit((OWLAspect) this);
        } else {
            ceDelegate.accept(visitor);
        }
    }

    @Nonnull
    @Override
    public <O> O accept(@Nonnull OWLObjectVisitorEx<O> visitor) {
        return ceDelegate.accept(visitor);
    }

    @Override
    public void addSignatureEntitiesToSet(@Nonnull Set<OWLEntity> entities) {
        entities.addAll(ceDelegate.getSignature());
    }

    @Override
    public void addAnonymousIndividualsToSet(@Nonnull Set<OWLAnonymousIndividual> anons) {
        anons.addAll(ceDelegate.getAnonymousIndividuals());
    }

    @Nonnull
    @Override
    public Set<OWLAnnotation> getAnnotations() {
        return annotations;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof OWLAnonymousAspectImpl)) return false;
        if (!super.equals(o)) return false;
        OWLAnonymousAspectImpl that = (OWLAnonymousAspectImpl) o;
        return Objects.equals(ceDelegate, that.ceDelegate);
    }

    @Override
    public int hashCode() {
        return 8039 * ceDelegate.hashCode();
    }

}

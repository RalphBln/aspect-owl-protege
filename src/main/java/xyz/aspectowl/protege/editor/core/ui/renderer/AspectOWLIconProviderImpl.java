package xyz.aspectowl.protege.editor.core.ui.renderer;

import org.protege.editor.owl.ui.renderer.OWLClassIcon;
import org.protege.editor.owl.ui.renderer.OWLIconProvider;
import org.protege.editor.owl.ui.renderer.context.DefinedClassChecker;
import org.semanticweb.owlapi.model.*;
import xyz.aspectowl.owlapi.model.OWLAspectAssertionAxiom;
import xyz.aspectowl.protege.editor.core.ui.OWLAspectIcon;

import javax.swing.Icon;
import java.util.HashSet;
import java.util.Set;

/** One snapshot per workspace, shared by the hierarchy, frame lists and editors. */
public final class AspectOWLIconProviderImpl implements OWLIconProvider {
    private final OWLIconProvider original;
    private final DefinedClassChecker defined;
    private Set<OWLClassExpression> advice = Set.of();

    public AspectOWLIconProviderImpl(OWLIconProvider original, DefinedClassChecker defined) {
        this.original = original;
        this.defined = defined;
    }

    public void refresh(Set<OWLOntology> activeOntologies) {
        var expressions = new HashSet<OWLClassExpression>();
        for (var ontology : activeOntologies) {
            for (var assertion : ontology.getAxioms(OWLAspectAssertionAxiom.TYPE)) {
                // A nested assertion has its own advice. Its full axiom signature
                // would also include the join point and all enclosing assertions.
                var expression = assertion.getAspect().asClassExpression();
                expressions.add(expression);
                expressions.addAll(expression.getClassesInSignature());
            }
        }
        advice = expressions;
    }

    @Override
    public Icon getIcon(OWLObject object) {
        if (object instanceof OWLClassExpression expression) {
            var type = expression instanceof OWLClass cls && defined.isDefinedClass(cls)
                    ? OWLClassIcon.Type.DEFINED : OWLClassIcon.Type.PRIMITIVE;
            return new OWLAspectIcon(type, OWLClassIcon.FillType.FILLED, () -> advice.contains(expression));
        }
        return original.getIcon(object);
    }
}

package xyz.aspectowl.owlapi.model.impl;

import org.semanticweb.owlapi.model.AxiomType;
import xyz.aspectowl.owlapi.model.OWLAspectAssertionAxiom;

/** OWL API 4 has a final AxiomType with no public extension factory. Keep the
 * custom key local to our ontologies, leaving the global OWL type set alone. */
public final class AspectAxiomType {
    public static final AxiomType<OWLAspectAssertionAxiom> ASPECT_ASSERTION = create();

    private AspectAxiomType() {}

    @SuppressWarnings("unchecked")
    private static AxiomType<OWLAspectAssertionAxiom> create() {
        try {
            var constructor = AxiomType.class.getDeclaredConstructor(
                    Class.class, int.class, String.class, boolean.class, boolean.class, boolean.class);
            constructor.setAccessible(true);
            int index = AxiomType.AXIOM_TYPES.stream().mapToInt(AxiomType::getIndex).max().orElseThrow() + 1;
            return constructor.newInstance(OWLAspectAssertionAxiom.class, index, "AspectAssertion", false, false, true);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}

package xyz.aspectowl.owlapi.model;

import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.util.CollectionFactory;

import java.util.Objects;
import java.util.Set;

public class AspectOWLJoinPointAxiomPointcut extends AspectOWLAxiomPointcut {

    private final OWLAxiom joinPointAxiom;

    public AspectOWLJoinPointAxiomPointcut(OWLAxiom joinPointAxiom) {
        this.joinPointAxiom = joinPointAxiom.getAxiomWithoutAnnotations();
    }

    public OWLAxiom getJoinPointAxiom() {
        return joinPointAxiom;
    }

    @Override
    public int compareTo(AspectOWLPointcut other) {
        if (other instanceof AspectOWLJoinPointAxiomPointcut join) {
            return joinPointAxiom.compareTo(join.joinPointAxiom);
        }
        return 1;
    }

    @Override
    public Set<OWLAxiom> getAssertedAxiomsInPointcut() {
        return CollectionFactory.createSet(joinPointAxiom);
    }

    @Override
    public Set<OWLAxiom> getInferredAxiomsInPointcut() {
        // TODO
        return null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AspectOWLJoinPointAxiomPointcut)) return false;
        AspectOWLJoinPointAxiomPointcut that = (AspectOWLJoinPointAxiomPointcut) o;
        return Objects.equals(joinPointAxiom, that.joinPointAxiom);
    }

    @Override
    public int hashCode() {
        return joinPointAxiom.hashCode() * 13 + 1;
    }

    @Override
    public String toString() {
        return joinPointAxiom.toString();
    }
}

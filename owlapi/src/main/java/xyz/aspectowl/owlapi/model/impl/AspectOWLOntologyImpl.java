package xyz.aspectowl.owlapi.model.impl;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.locks.ReadWriteLock;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.model.parameters.Imports;
import uk.ac.manchester.cs.owl.owlapi.OWLOntologyFactoryImpl;
import uk.ac.manchester.cs.owl.owlapi.OWLOntologyImpl;
import uk.ac.manchester.cs.owl.owlapi.concurrent.ConcurrentOWLOntologyImpl;
import xyz.aspectowl.owlapi.model.*;

/** Keep the OWL API manager's locking and expose the aspect interface on the returned ontology. */
public final class AspectOWLOntologyImpl extends ConcurrentOWLOntologyImpl implements AspectOrientedOWLOntology {
    private AspectOWLOntologyImpl(OWLOntologyManager manager, OWLOntologyID id, ReadWriteLock lock) {
        super(new LogicalOntology(manager, id), lock);
    }

    public static void install(OWLOntologyManager manager) {
        manager.setOntologyFactories(Set.of(new OWLOntologyFactoryImpl(new Builder())));
    }

    private static final class Builder implements OWLOntologyBuilder {
        private ReadWriteLock lock;

        @Override public void setLock(ReadWriteLock lock) {
            this.lock = lock;
        }

        @Override public OWLOntology createOWLOntology(OWLOntologyManager manager, OWLOntologyID id) {
            return new AspectOWLOntologyImpl(manager, id, lock);
        }
    }

    @Override
    public Set<OWLAspect> getAspects() {
        Set<OWLAspect> aspects = new HashSet<>();
        getAxioms(OWLAspectAssertionAxiom.TYPE).forEach(ax -> aspects.add(ax.getAspect()));
        return aspects;
    }

    // OWL API 4 counts logical axioms by iterating a closed list of built-in types.
    // Imports.INCLUDED already calls each ontology's EXCLUDED method.
    private static final class LogicalOntology extends OWLOntologyImpl {
        LogicalOntology(OWLOntologyManager manager, OWLOntologyID id) {
            super(manager, id);
        }

        @Override public Set<OWLLogicalAxiom> getLogicalAxioms() {
            return getLogicalAxioms(Imports.EXCLUDED);
        }

        @Override public Set<OWLLogicalAxiom> getLogicalAxioms(Imports imports) {
            var result = super.getLogicalAxioms(imports);
            if (imports == Imports.EXCLUDED) {
                result.addAll(getAxioms(OWLAspectAssertionAxiom.TYPE));
            }
            return result;
        }

        @Override public int getLogicalAxiomCount() {
            return getLogicalAxiomCount(Imports.EXCLUDED);
        }

        @Override public int getLogicalAxiomCount(Imports imports) {
            int count = super.getLogicalAxiomCount(imports);
            return imports == Imports.EXCLUDED ? count + getAxiomCount(OWLAspectAssertionAxiom.TYPE) : count;
        }
    }
}

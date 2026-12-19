package xyz.aspectowl.owlapi.model.impl;

import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.semanticweb.owlapi.apibinding.OWLManager;
import uk.ac.manchester.cs.owl.owlapi.OWLOntologyManagerImpl;
import xyz.aspectowl.owlapi.model.OWLAspectManager;

/** Standalone entry point with OWL API defaults and AspectOWL functional syntax. */
public final class AspectOWLOntologyManagerImpl extends OWLOntologyManagerImpl {
    private final OWLAspectManager aspects;

    public AspectOWLOntologyManagerImpl() {
        this(new AspectOWLDataFactoryImpl());
    }

    private AspectOWLOntologyManagerImpl(AspectOWLDataFactoryImpl factory) {
        super(factory, new ReentrantReadWriteLock());
        var defaults = OWLManager.createConcurrentOWLOntologyManager();
        getOntologyParsers().add(defaults.getOntologyParsers());
        getOntologyStorers().add(defaults.getOntologyStorers());
        aspects = new OWLAspectManager(factory);
        aspects.configure(this);
    }

    public OWLAspectManager getAspectManager() {
        return aspects;
    }
}

package xyz.aspectowl.protege.editorkit;

import org.protege.editor.core.Disposable;
import org.protege.editor.owl.model.*;
import org.protege.editor.owl.model.entity.OWLEntityFactory;
import org.protege.editor.owl.model.event.EventType;
import org.protege.editor.owl.model.event.OWLModelManagerListener;
import org.protege.editor.owl.model.find.OWLEntityFinder;
import org.protege.editor.owl.model.hierarchy.OWLHierarchyManager;
import org.protege.editor.owl.model.history.HistoryManager;
import org.protege.editor.owl.model.inference.OWLReasonerManager;
import org.protege.editor.owl.model.inference.ReasonerPreferences;
import org.protege.editor.owl.model.io.IOListener;
import org.protege.editor.owl.model.library.OntologyCatalogManager;
import org.protege.editor.owl.model.selection.ontologies.OntologySelectionStrategy;
import org.protege.editor.owl.ui.clsdescriptioneditor.OWLExpressionCheckerFactory;
import org.protege.editor.owl.ui.error.OntologyLoadErrorHandler;
import org.protege.editor.owl.ui.explanation.ExplanationManager;
import org.protege.editor.owl.ui.renderer.OWLModelManagerEntityRenderer;
import org.protege.editor.owl.ui.renderer.OWLObjectRenderer;
import org.protege.editor.owl.ui.renderer.RenderingEscapeUtils.RenderingEscapeSetting;
import org.protege.xmlcatalog.XMLCatalog;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.reasoner.OWLReasoner;
import java.io.File;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import xyz.aspectowl.owlapi.model.OWLAspectManager;
import xyz.aspectowl.owlapi.model.OWLAspectAssertionAxiom;
import xyz.aspectowl.parser.AspectOWLOntologyPreSaveChecker;
import xyz.aspectowl.rdf.renderer.AspectOWLTrigStorerFactory;

/**
 * Protégé owns the backing manager, its listeners, history and reasoner.
 * Route reloads through the same AspectOWL-aware loading path as Open.
 */
public final class AspectOWLModelManagerImpl implements OWLModelManager {
    private final OWLModelManagerImpl delegate;
    private final OWLAspectManager aspects = new OWLAspectManager();
    private final AspectOWLOntologyPreSaveChecker checker;
    private final AspectOntologyIO io;

    AspectOWLModelManagerImpl(OWLModelManagerImpl delegate, AspectOWLEditorKit kit) {
        this.delegate = delegate;
        var manager = delegate.getOWLOntologyManager();
        aspects.configure(manager);
        manager.getOntologyStorers().add(new AspectOWLTrigStorerFactory(aspects));
        checker = new AspectOWLOntologyPreSaveChecker(manager);
        delegate.addIOListener(checker);
        io = new AspectOntologyIO(delegate, kit);
    }

    public OWLAspectManager getAspectManager() {
        return aspects;
    }

    void loadOntology(URI uri) throws OWLOntologyCreationException {
        io.load(uri);
    }

    @Override
    public OWLOntology reload(OWLOntology ontology) throws OWLOntologyCreationException {
        return io.reload(ontology);
    }

    void detach() {
        delegate.removeIOListener(checker);
    }

    @Override
    public void applyChange(OWLOntologyChange change) {
        if (change instanceof RemoveAxiom) {
            applyChanges(List.of(change));
        } else {
            delegate.applyChange(change);
        }
    }

    @Override
    public void applyChanges(List<? extends OWLOntologyChange> changes) {
        delegate.applyChanges(withAspects(aspects, changes));
    }

    // Protégé frame edits consist of Remove(old), Add(new). Keep their aspects
    // in the same history entry. Renames and explicit aspect edits supply their
    // own changes and must not be rewritten.
    static List<? extends OWLOntologyChange> withAspects(OWLAspectManager aspects,
                                                        List<? extends OWLOntologyChange> changes) {
        if (changes.isEmpty() || changes.size() > 2 || !(changes.getFirst() instanceof RemoveAxiom remove)
                || remove.getAxiom() instanceof OWLAspectAssertionAxiom
                || !aspects.hasAssertedAspects(remove.getOntology(), remove.getAxiom())) {
            return changes;
        }
        if (changes.size() == 1) {
            return aspects.replaceChanges(remove.getOntology(), remove.getAxiom(), null);
        }
        if (changes.getLast() instanceof AddAxiom add && add.getOntology().equals(remove.getOntology())
                && add.getAxiom().isOfType(remove.getAxiom().getAxiomType())) {
            return aspects.replaceChanges(remove.getOntology(), remove.getAxiom(), add.getAxiom());
        }
        return changes;
    }

    @Override public boolean isDirty() { return delegate.isDirty(); }
    @Override public <T extends Disposable> void put(Object key, T object) { delegate.put(key, object); }
    @Override public <T extends Disposable> T get(Object key) { return delegate.get(key); }
    @Override public void dispose() { delegate.dispose(); }
    @Override public void addListener(OWLModelManagerListener listener) { delegate.addListener(listener); }
    @Override public void removeListener(OWLModelManagerListener listener) { delegate.removeListener(listener); }
    @Override public void fireEvent(EventType event) { delegate.fireEvent(event); }
    @Override public void addIOListener(IOListener listener) { delegate.addIOListener(listener); }
    @Override public void removeIOListener(IOListener listener) { delegate.removeIOListener(listener); }
    @Override public OWLOntology createNewOntology(OWLOntologyID ontologyID, URI physicalURI) throws OWLOntologyCreationException { return delegate.createNewOntology(ontologyID, physicalURI); }
    @Override public boolean removeOntology(OWLOntology ont) { return delegate.removeOntology(ont); }
    @Override public void save() throws OWLOntologyStorageException { delegate.save(); }
    @Override public void save(OWLOntology ont) throws OWLOntologyStorageException { delegate.save(ont); }
    @Override public boolean isDirty(OWLOntology ontology) { return delegate.isDirty(ontology); }
    @Override public void setClean(OWLOntology ontology) { delegate.setClean(ontology); }
    @Override public Set<OWLOntology> getOntologies() { return delegate.getOntologies(); }
    @Override public Set<OWLOntology> getDirtyOntologies() { return delegate.getDirtyOntologies(); }
    @Override public void setDirty(OWLOntology ontology) { delegate.setDirty(ontology); }
    @Override public OWLOntology getActiveOntology() { return delegate.getActiveOntology(); }
    @Override public Set<OWLOntology> getActiveOntologies() { return delegate.getActiveOntologies(); }
    @Override public boolean isActiveOntologyMutable() { return delegate.isActiveOntologyMutable(); }
    @Override public boolean isMutable(OWLOntology ontology) { return delegate.isMutable(ontology); }
    @Override public OntologyCatalogManager getOntologyCatalogManager() { return delegate.getOntologyCatalogManager(); }
    @Override public ExplanationManager getExplanationManager() { return delegate.getExplanationManager(); }
    @Override public void setExplanationManager(ExplanationManager explanations) { delegate.setExplanationManager(explanations); }
    @Override public OWLHierarchyManager getOWLHierarchyManager() { return delegate.getOWLHierarchyManager(); }
    @Override public void setActiveOntology(OWLOntology activeOntology) { delegate.setActiveOntology(activeOntology); }
    @Override public void setActiveOntologiesStrategy(OntologySelectionStrategy strategy) { delegate.setActiveOntologiesStrategy(strategy); }
    @Override public void registerOntologySelectionStrategy(OntologySelectionStrategy strategy) { delegate.registerOntologySelectionStrategy(strategy); }
    @Override public OntologySelectionStrategy getActiveOntologiesStrategy() { return delegate.getActiveOntologiesStrategy(); }
    @Override public Set<OntologySelectionStrategy> getActiveOntologiesStrategies() { return delegate.getActiveOntologiesStrategies(); }
    @Override public boolean isChangedEntity(OWLEntity entity) { return delegate.isChangedEntity(entity); }
    @Override public HistoryManager getHistoryManager() { return delegate.getHistoryManager(); }
    @Override public void addOntologyChangeListener(OWLOntologyChangeListener listener) { delegate.addOntologyChangeListener(listener); }
    @Override public void removeOntologyChangeListener(OWLOntologyChangeListener listener) { delegate.removeOntologyChangeListener(listener); }
    @Override public OWLModelManagerEntityRenderer getOWLEntityRenderer() { return delegate.getOWLEntityRenderer(); }
    @Override public void refreshRenderer() { delegate.refreshRenderer(); }
    @Override public void setOWLEntityRenderer(OWLModelManagerEntityRenderer renderer) { delegate.setOWLEntityRenderer(renderer); }
    @Override public OWLObjectRenderer getOWLObjectRenderer() { return delegate.getOWLObjectRenderer(); }
    @Override public OWLExpressionCheckerFactory getOWLExpressionCheckerFactory() { return delegate.getOWLExpressionCheckerFactory(); }
    @Override public OWLEntityFinder getOWLEntityFinder() { return delegate.getOWLEntityFinder(); }
    @Override public Comparator<OWLObject> getOWLObjectComparator() { return delegate.getOWLObjectComparator(); }
    @Override public OWLReasonerManager getOWLReasonerManager() { return delegate.getOWLReasonerManager(); }
    @Override public OWLReasoner getReasoner() { return delegate.getReasoner(); }
    @Override public ReasonerPreferences getReasonerPreferences() { return delegate.getReasonerPreferences(); }
    @Override public URI getOntologyPhysicalURI(OWLOntology ontology) { return delegate.getOntologyPhysicalURI(ontology); }
    @Override public void setPhysicalURI(OWLOntology ontology, URI physicalURI) { delegate.setPhysicalURI(ontology, physicalURI); }
    @Override public OWLEntityFactory getOWLEntityFactory() { return delegate.getOWLEntityFactory(); }
    @Override public void setOWLEntityFactory(OWLEntityFactory owlEntityFactory) { delegate.setOWLEntityFactory(owlEntityFactory); }
    @Override public OWLOntologyManager getOWLOntologyManager() { return delegate.getOWLOntologyManager(); }
    @Override public OWLDataFactory getOWLDataFactory() { return delegate.getOWLDataFactory(); }
    @Override public String getRendering(OWLObject object) { return delegate.getRendering(object); }
    @Override public String getDisabmiguatedRendering(OWLObject object, RenderingEscapeSetting renderingEscapeSetting) { return delegate.getDisabmiguatedRendering(object, renderingEscapeSetting); }
    @Override public void setMissingImportHandler(MissingImportHandler handler) { delegate.setMissingImportHandler(handler); }
    @Override public void setLoadErrorHandler(OntologyLoadErrorHandler handler) { delegate.setLoadErrorHandler(handler); }
    @Override public XMLCatalog addRootFolder(File dir) { return delegate.addRootFolder(dir); }
    @Override public boolean isDeprecated(OWLObject entity) { return delegate.isDeprecated(entity); }
}

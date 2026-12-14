package xyz.aspectowl.protege.editorkit;

import org.protege.editor.owl.model.DocumentFormatMapper;
import org.protege.editor.owl.model.DocumentFormatUpdater;
import org.protege.editor.owl.model.OWLModelManagerImpl;
import org.protege.editor.owl.model.event.EventType;
import org.protege.editor.owl.model.io.*;
import org.protege.editor.owl.ui.ontology.imports.missing.MissingImportHandlerUI;
import org.protege.editor.owl.ui.util.ProgressDialog;
import org.semanticweb.owlapi.io.IRIDocumentSource;
import org.semanticweb.owlapi.model.*;
import org.semanticweb.owlapi.model.parameters.OntologyCopy;
import org.semanticweb.owlapi.util.SimpleIRIMapper;
import org.slf4j.LoggerFactory;
import xyz.aspectowl.owlapi.model.impl.AspectOWLOntologyManagerImpl;

import javax.swing.*;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

/** Load into an isolated manager. Only transfer successfully parsed documents. */
final class AspectOntologyIO {
    private final OWLModelManagerImpl model;
    private final OWLOntologyManager manager;
    private final UserResolvedIRIMapper userMapper;

    AspectOntologyIO(OWLModelManagerImpl model, AspectOWLEditorKit kit) {
        this.model = model;
        manager = model.getOWLOntologyManager();
        userMapper = new UserResolvedIRIMapper(new MissingImportHandlerUI(kit));
    }

    private OWLOntology read(URI uri, OWLOntology reloading) throws OWLOntologyCreationException {
        var loading = new AspectOWLOntologyManagerImpl();
        userMapper.reset();
        loading.getIRIMappers().add(userMapper);
        loading.getIRIMappers().add(new WebConnectionIRIMapper());
        loading.getIRIMappers().add(new AutoMappedRepositoryIRIMapper(model.getOntologyCatalogManager(), uri));
        loading.getIRIMappers().add(manager.getIRIMappers());
        if (reloading != null) {
            for (var existing : manager.getOntologies()) {
                if (!existing.equals(reloading)) {
                    var copy = loading.createOntology(existing.getOntologyID());
                    loading.setOntologyDocumentIRI(copy, manager.getOntologyDocumentIRI(existing));
                    loading.addAxioms(copy, existing.getAxioms(AxiomType.DECLARATION));
                }
            }
        }
        var config = manager.getOntologyLoaderConfiguration()
                .setMissingImportHandlingStrategy(MissingImportHandlingStrategy.SILENT);
        var source = new IRIDocumentSource(IRI.create(uri));
        if (!SwingUtilities.isEventDispatchThread()) {
            return loading.loadOntologyFromOntologyDocument(source, config);
        }
        var dialog = new ProgressDialog();
        loading.addOntologyLoaderListener(new ProgressDialogOntologyLoaderListener(dialog,
                LoggerFactory.getLogger(AspectOntologyIO.class)));
        var task = new SwingWorker<OWLOntology, Void>() {
            @Override
            protected OWLOntology doInBackground() throws OWLOntologyCreationException {
                return loading.loadOntologyFromOntologyDocument(source, config);
            }

            @Override
            protected void done() {
                dialog.setVisible(false);
            }
        };
        task.execute();
        dialog.setVisible(true);
        try {
            return task.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OWLOntologyCreationException(e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof OWLOntologyCreationException cause) {
                throw cause;
            }
            throw new OWLOntologyCreationException(e.getCause());
        }
    }

    private void transfer(OWLOntology root, OWLOntology skip) throws OWLOntologyCreationException {
        var loading = root.getOWLOntologyManager();
        var updater = new DocumentFormatUpdater(new DocumentFormatMapper());
        for (var ontology : loading.getOntologies()) {
            var id = ontology.getOntologyID();
            if (ontology == skip || manager.contains(id)) {
                continue;
            }
            var iri = loading.getOntologyDocumentIRI(ontology);
            model.fireBeforeLoadEvent(id, iri.toURI());
            manager.copyOntology(ontology, OntologyCopy.MOVE);
            updater.updateFormat(ontology);
            if (id.getDefaultDocumentIRI().isPresent()) {
                manager.getIRIMappers().add(new SimpleIRIMapper(id.getDefaultDocumentIRI().get(), iri));
            }
            model.fireAfterLoadEvent(id, iri.toURI());
        }
    }

    void load(URI uri) throws OWLOntologyCreationException {
        var root = read(uri, null);
        transfer(root, null);
        model.setActiveOntology(manager.getOntology(root.getOntologyID()));
        model.fireEvent(EventType.ONTOLOGY_LOADED);
    }

    OWLOntology reload(OWLOntology ontology) throws OWLOntologyCreationException {
        URI uri = manager.getOntologyDocumentIRI(ontology).toURI();
        var fresh = read(uri, ontology);
        var changes = diff(ontology, fresh);
        transfer(fresh, fresh);
        model.fireBeforeLoadEvent(ontology.getOntologyID(), uri);
        manager.applyChanges(changes);
        manager.setOntologyFormat(ontology, fresh.getOWLOntologyManager().getOntologyFormat(fresh));
        model.setClean(ontology);
        model.setActiveOntologiesStrategy(model.getActiveOntologiesStrategy());
        model.refreshRenderer();
        model.fireAfterLoadEvent(ontology.getOntologyID(), uri);
        model.fireEvent(EventType.ONTOLOGY_RELOADED);
        return ontology;
    }

    static List<OWLOntologyChange> diff(OWLOntology current, OWLOntology fresh) {
        List<OWLOntologyChange> changes = new ArrayList<>();
        var oldImports = current.getImportsDeclarations();
        var newImports = fresh.getImportsDeclarations();
        oldImports.stream().filter(d -> !newImports.contains(d)).forEach(d -> changes.add(new RemoveImport(current, d)));
        newImports.stream().filter(d -> !oldImports.contains(d)).forEach(d -> changes.add(new AddImport(current, d)));
        var oldAnnotations = current.getAnnotations();
        var newAnnotations = fresh.getAnnotations();
        oldAnnotations.stream().filter(a -> !newAnnotations.contains(a))
                .forEach(a -> changes.add(new RemoveOntologyAnnotation(current, a)));
        newAnnotations.stream().filter(a -> !oldAnnotations.contains(a))
                .forEach(a -> changes.add(new AddOntologyAnnotation(current, a)));
        current.getAxioms().stream().filter(a -> !fresh.containsAxiom(a)).forEach(a -> changes.add(new RemoveAxiom(current, a)));
        fresh.getAxioms().stream().filter(a -> !current.containsAxiom(a)).forEach(a -> changes.add(new AddAxiom(current, a)));
        if (!current.getOntologyID().equals(fresh.getOntologyID())) {
            changes.add(new SetOntologyID(current, fresh.getOntologyID()));
        }
        return changes;
    }
}
